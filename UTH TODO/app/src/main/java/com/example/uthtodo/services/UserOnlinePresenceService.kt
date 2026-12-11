package com.example.uthtodo.services

import androidx.compose.runtime.mutableStateOf
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ServerValue
import com.google.firebase.database.ValueEventListener
import java.util.UUID

object PresenceService {
    val status = mutableStateOf("Đang kết nối")

    private val realtimeDb: FirebaseDatabase by lazy {
        FirebaseDatabase.getInstance()
    }

    private var connectionObserver: ValueEventListener? = null
    private var activeUserId: String? = null

    fun start(userId: String) {
        activeUserId = userId
        realtimeDb.goOnline()

        val sessionKey = UUID.randomUUID().toString()
        val sessionReference = realtimeDb.getReference("presence")
            .child(userId)
            .child(sessionKey)

        val observer = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (activeUserId != userId) return

                val isConnected = snapshot.getValue(Boolean::class.java) == true
                if (isConnected) {
                    val offlinePayload = mapOf(
                        "online" to false,
                        "updatedAt" to ServerValue.TIMESTAMP
                    )
                    sessionReference.onDisconnect()
                        .setValue(offlinePayload)
                        .addOnSuccessListener {
                            if (activeUserId == userId) {
                                val onlinePayload = mapOf(
                                    "online" to true,
                                    "updatedAt" to ServerValue.TIMESTAMP
                                )
                                sessionReference.setValue(onlinePayload)
                                    .addOnCompleteListener { task ->
                                        status.value = if (task.isSuccessful) {
                                            "Trực tuyến"
                                        } else {
                                            "Chưa cập nhật trạng thái kết nối"
                                        }
                                    }
                            }
                        }
                        .addOnFailureListener {
                            status.value = "Chưa cập nhật trạng thái kết nối"
                        }
                } else {
                    status.value = "Ngoại tuyến"
                }
            }

            override fun onCancelled(error: DatabaseError) {
                status.value = "Chưa cập nhật trạng thái kết nối"
            }
        }

        connectionObserver = observer
        realtimeDb.getReference(".info/connected").addValueEventListener(observer)
    }

    fun stop() {
        activeUserId = null
        connectionObserver?.let { observer ->
            realtimeDb.getReference(".info/connected").removeEventListener(observer)
        }
        connectionObserver = null

        // Tự động ngắt kết nối client
        realtimeDb.goOffline()
        status.value = "Chưa đăng nhập"
    }
}
