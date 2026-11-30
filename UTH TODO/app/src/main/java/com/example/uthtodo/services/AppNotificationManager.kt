package com.example.uthtodo.services

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.uthtodo.MainActivity
import com.example.uthtodo.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.installations.FirebaseInstallations
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

data class TodoNotice(
    val title: String,
    val body: String,
    val receivedAt: Long
)

object NotificationService {
    private const val UPDATE_CHANNEL_ID = "uth_todo_updates"
    private const val PREF_NOTICES_FILE = "uth_notices"

    private lateinit var appContext: Context
    private var currentBoundUid: String? = null

    val notices = mutableStateListOf<TodoNotice>()
    val openInbox = mutableStateOf(false)
    val tokenStatus = mutableStateOf("Đang đăng ký thiết bị")

    fun initialize(context: Context) {
        appContext = context.applicationContext
        setupNotificationChannel()
    }

    private fun setupNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                UPDATE_CHANNEL_ID,
                "Cập nhật công việc",
                NotificationManager.IMPORTANCE_DEFAULT
            )
            val manager = appContext.getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    fun bindUser(uid: String?) {
        currentBoundUid = uid
        notices.clear()
        if (uid.isNullOrBlank()) return

        val sharedPrefs = appContext.getSharedPreferences(PREF_NOTICES_FILE, Context.MODE_PRIVATE)
        val rawJson = sharedPrefs.getString(uid, "[]") ?: "[]"

        runCatching {
            val jsonArray = JSONArray(rawJson)
            val list = mutableListOf<TodoNotice>()
            for (index in 0 until jsonArray.length()) {
                val item = jsonArray.getJSONObject(index)
                list.add(
                    TodoNotice(
                        title = item.getString("title"),
                        body = item.getString("body"),
                        receivedAt = item.getLong("at")
                    )
                )
            }
            notices.addAll(list)
        }
    }

    fun registerDevice() {
        val user = FirebaseAuth.getInstance().currentUser ?: return
        val currentUid = user.uid

        FirebaseInstallations.getInstance().id.addOnSuccessListener { installationId ->
            FirebaseMessaging.getInstance().token.addOnSuccessListener { fcmToken ->
                val activeUid = FirebaseAuth.getInstance().currentUser?.uid
                if (activeUid != currentUid) return@addOnSuccessListener

                val devicePayload = hashMapOf<String, Any>(
                    "token" to fcmToken,
                    "platform" to "android",
                    "updatedAt" to System.currentTimeMillis()
                )

                FirebaseFirestore.getInstance()
                    .collection("users")
                    .document(currentUid)
                    .collection("devices")
                    .document(installationId)
                    .set(devicePayload)
                    .addOnCompleteListener { task ->
                        tokenStatus.value = if (task.isSuccessful) {
                            "Đã đăng ký nhận thông báo"
                        } else {
                            "Chưa lưu được thiết bị"
                        }
                    }
            }.addOnFailureListener {
                tokenStatus.value = "Chưa lấy được mã thiết bị"
            }
        }
    }

    suspend fun unregisterDevice() {
        val activeUid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val installationId = FirebaseInstallations.getInstance().id.await()

        FirebaseFirestore.getInstance()
            .collection("users")
            .document(activeUid)
            .collection("devices")
            .document(installationId)
            .delete()
            .await()
    }

    fun handleIntent(intent: Intent?) {
        if (intent == null) return
        val shouldOpen = intent.getBooleanExtra("open_notifications", false) ||
                intent.hasExtra("google.message_id")

        if (shouldOpen) {
            if (intent.hasExtra("notice_title")) {
                val title = intent.getStringExtra("notice_title") ?: "Cập nhật công việc"
                val body = intent.getStringExtra("notice_body").orEmpty()
                rememberNotice(title, body)
            }
            openInbox.value = true
        }
    }

    fun rememberNotice(title: String, body: String) {
        val uid = currentBoundUid ?: return
        val newNotice = TodoNotice(title, body, System.currentTimeMillis())
        notices.add(0, newNotice)

        while (notices.size > 50) {
            notices.removeAt(notices.lastIndex)
        }

        saveNoticesToStorage(uid)
    }

    private fun saveNoticesToStorage(uid: String) {
        val jsonArray = JSONArray()
        for (notice in notices) {
            val jsonObject = JSONObject().apply {
                put("title", notice.title)
                put("body", notice.body)
                put("at", notice.receivedAt)
            }
            jsonArray.put(jsonObject)
        }

        appContext.getSharedPreferences(PREF_NOTICES_FILE, Context.MODE_PRIVATE)
            .edit()
            .putString(uid, jsonArray.toString())
            .apply()
    }

    fun show(title: String, body: String, test: Boolean = false) {
        if (FirebaseAuth.getInstance().currentUser == null) return
        rememberNotice(title, body)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val hasPermission = ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasPermission) return
        }

        if (!NotificationManagerCompat.from(appContext).areNotificationsEnabled()) {
            return
        }

        val launchIntent = Intent(appContext, MainActivity::class.java).apply {
            putExtra("open_notifications", true)
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }

        val pendingIntent = PendingIntent.getActivity(
            appContext,
            1,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(appContext, UPDATE_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_todo)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        val notificationId = if (test) 1001 else (System.currentTimeMillis() % 100000).toInt()
        val manager = appContext.getSystemService(NotificationManager::class.java)
        manager?.notify(notificationId, notification)
    }
}

class AppFirebaseMessagingService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        NotificationService.registerDevice()
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val title = message.notification?.title
            ?: message.data["title"]
            ?: "Cập nhật công việc"

        val body = message.notification?.body
            ?: message.data["body"].orEmpty()

        NotificationService.show(title, body)
    }
}
