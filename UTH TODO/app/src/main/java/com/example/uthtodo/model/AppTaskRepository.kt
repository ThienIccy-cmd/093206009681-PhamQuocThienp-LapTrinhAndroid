package com.example.uthtodo.model

import androidx.compose.runtime.mutableStateOf
import com.example.uthtodo.data.TaskGraph
import com.example.uthtodo.services.AnalyticsService
import com.example.uthtodo.services.CrashlyticsService
import com.example.uthtodo.services.NotificationService
import com.example.uthtodo.services.PresenceService
import com.google.firebase.auth.FirebaseUser

object TodoRepository {
    val currentUser = mutableStateOf(UserProfile())
    private var boundAccountUid: String? = null

    fun updateWithFirebaseUser(user: FirebaseUser?) {
        val mappedProfile = if (user == null) {
            UserProfile()
        } else {
            val displayName = user.displayName?.takeIf { it.isNotBlank() }
            val fallbackName = if (user.isAnonymous) {
                "Khách"
            } else {
                user.email?.substringBefore('@') ?: "Người dùng"
            }

            val hasGoogleProvider = user.providerData.any { provider ->
                provider.providerId == "google.com"
            }

            UserProfile(
                uid = user.uid,
                name = displayName ?: fallbackName,
                email = user.email,
                isAnonymous = user.isAnonymous,
                isGoogleLinked = hasGoogleProvider,
                photoUrl = user.photoUrl?.toString()
            )
        }

        currentUser.value = mappedProfile

        val activeUid = user?.uid
        if (boundAccountUid == activeUid) return

        PresenceService.stop()
        TaskGraph.repository.clear()
        com.example.uthtodo.features.FeatureGraph.store.bind(activeUid)

        boundAccountUid = activeUid
        NotificationService.bindUser(activeUid)
        CrashlyticsService.setUserId(activeUid.orEmpty())
        AnalyticsService.setUser(user)

        if (user != null) {
            PresenceService.start(user.uid)
            NotificationService.registerDevice()
        }
    }
}
