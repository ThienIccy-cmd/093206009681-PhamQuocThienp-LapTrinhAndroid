package com.example.uthtodo.services

import android.os.Bundle
import androidx.compose.runtime.mutableStateOf
import com.example.uthtodo.BuildConfig
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.google.firebase.inappmessaging.FirebaseInAppMessaging
import com.google.firebase.remoteconfig.ConfigUpdate
import com.google.firebase.remoteconfig.ConfigUpdateListener
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfigException
import com.google.firebase.remoteconfig.FirebaseRemoteConfigSettings

object AnalyticsService {
    private val firebaseAnalytics: FirebaseAnalytics
        get() {
            val appCtx = FirebaseAuth.getInstance().app.applicationContext
            return FirebaseAnalytics.getInstance(appCtx)
        }

    fun setUser(user: FirebaseUser?) {
        firebaseAnalytics.setUserId(user?.uid)

        val accountType = when {
            user == null -> null
            user.isAnonymous -> "guest"
            else -> "registered"
        }
        firebaseAnalytics.setUserProperty("account_type", accountType)
    }

    fun logScreen(screenName: String) {
        val bundle = Bundle().apply {
            putString(FirebaseAnalytics.Param.SCREEN_NAME, screenName)
            putString(FirebaseAnalytics.Param.SCREEN_CLASS, "MainActivity")
        }
        firebaseAnalytics.logEvent(FirebaseAnalytics.Event.SCREEN_VIEW, bundle)
        FirebaseInAppMessaging.getInstance().triggerEvent("screen_$screenName")
    }

    fun logLogin(loginMethod: String) {
        val bundle = Bundle().apply {
            putString(FirebaseAnalytics.Param.METHOD, loginMethod)
        }
        firebaseAnalytics.logEvent(FirebaseAnalytics.Event.LOGIN, bundle)
    }

    fun event(name: String, category: String? = null, completed: Boolean? = null) {
        val bundle = Bundle()
        if (category != null) {
            bundle.putString("category", category)
        }
        if (completed != null) {
            bundle.putLong("completed", if (completed) 1L else 0L)
        }
        firebaseAnalytics.logEvent(name, bundle)
        FirebaseInAppMessaging.getInstance().triggerEvent(name)
    }
}

object CrashlyticsService {
    fun setUserId(uid: String) {
        FirebaseCrashlytics.getInstance().setUserId(uid)
    }

    fun logError(operationName: String, error: Throwable) {
        val crashlytics = FirebaseCrashlytics.getInstance()
        crashlytics.log(operationName)
        val wrappedException = IllegalStateException("$operationName (${error.javaClass.simpleName})")
        crashlytics.recordException(wrappedException)
    }

    fun sendDemoReport() {
        val testReport = IllegalStateException("UTH Todo BT2 non-fatal verification")
        FirebaseCrashlytics.getInstance().recordException(testReport)
    }
}

object RemoteConfigService {
    val banner = mutableStateOf("Mỗi bước nhỏ hôm nay đều có ý nghĩa!")
    val showAds = mutableStateOf(true)
    val status = mutableStateOf("Đang tải cấu hình")

    private val remoteConfig: FirebaseRemoteConfig
        get() = FirebaseRemoteConfig.getInstance()

    fun initialize() {
        val intervalSeconds = if (BuildConfig.DEBUG) 0L else 3600L
        val configSettings = FirebaseRemoteConfigSettings.Builder()
            .setMinimumFetchIntervalInSeconds(intervalSeconds)
            .build()

        remoteConfig.setConfigSettingsAsync(configSettings)

        val defaultParameters = mapOf<String, Any>(
            "banner_message" to banner.value,
            "show_test_ads" to true
        )
        remoteConfig.setDefaultsAsync(defaultParameters)
            .addOnCompleteListener {
                refresh()
            }

        remoteConfig.addOnConfigUpdateListener(object : ConfigUpdateListener {
            override fun onUpdate(configUpdate: ConfigUpdate) {
                remoteConfig.activate().addOnSuccessListener {
                    syncValuesFromConfig()
                }
            }

            override fun onError(error: FirebaseRemoteConfigException) {
                status.value = "Đang dùng cấu hình đã lưu"
            }
        })
    }

    fun refresh() {
        remoteConfig.fetchAndActivate().addOnCompleteListener { task ->
            syncValuesFromConfig()
            status.value = if (task.isSuccessful) {
                "Đã cập nhật cấu hình"
            } else {
                "Đang dùng cấu hình đã lưu"
            }
        }
    }

    private fun syncValuesFromConfig() {
        val rawMessage = remoteConfig.getString("banner_message")
        banner.value = if (rawMessage.isNotBlank()) rawMessage else "Mỗi bước nhỏ hôm nay đều có ý nghĩa!"
        showAds.value = remoteConfig.getBoolean("show_test_ads")
    }
}
