package com.example.uthtodo.auth

import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.exceptions.ClearCredentialException
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.example.uthtodo.model.TodoRepository
import com.example.uthtodo.services.AnalyticsService
import com.example.uthtodo.services.NotificationService
import com.example.uthtodo.services.PresenceService
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.AuthCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

object AuthManager {
    private val firebaseAuth: FirebaseAuth
        get() = FirebaseAuth.getInstance()

    fun isUserLoggedIn(): Boolean {
        return firebaseAuth.currentUser != null
    }

    fun initAuthState() {
        val currentAccount = firebaseAuth.currentUser
        TodoRepository.updateWithFirebaseUser(currentAccount)
    }

    suspend fun signInAnonymously(): FirebaseUser {
        val authResult = firebaseAuth.signInAnonymously().await()
        val guestUser = authResult.user
            ?: throw IllegalStateException("Không nhận được thông tin tài khoản khách.")

        TodoRepository.updateWithFirebaseUser(guestUser)
        AnalyticsService.logLogin("anonymous")
        return guestUser
    }

    suspend fun signInWithGoogleToken(
        idToken: String,
        linkAnonymous: Boolean = false
    ): FirebaseUser {
        val googleAuthCredential: AuthCredential = GoogleAuthProvider.getCredential(idToken, null)
        val activeAccount = firebaseAuth.currentUser

        val authResult = if (linkAnonymous && activeAccount != null && activeAccount.isAnonymous) {
            activeAccount.linkWithCredential(googleAuthCredential).await()
        } else {
            firebaseAuth.signInWithCredential(googleAuthCredential).await()
        }

        val authenticatedUser = authResult.user
            ?: throw IllegalStateException("Không nhận được thông tin tài khoản Google.")

        TodoRepository.updateWithFirebaseUser(authenticatedUser)
        AnalyticsService.logLogin("google")
        return authenticatedUser
    }

    suspend fun signOut(context: Context) {
        withTimeoutOrNull(2500L) {
            runCatching {
                NotificationService.unregisterDevice()
            }
        }

        PresenceService.stop()
        firebaseAuth.signOut()
        TodoRepository.updateWithFirebaseUser(null)

        try {
            val credentialMgr = CredentialManager.create(context)
            credentialMgr.clearCredentialState(ClearCredentialStateRequest())
        } catch (credentialErr: ClearCredentialException) {
            Log.w("AuthManager", "Không thể xóa phiên Credential Manager: ${credentialErr.message}")
        }
    }

    fun errorMessage(error: Exception): String {
        return when (error) {
            is GetCredentialCancellationException -> {
                "Bạn đã hủy đăng nhập Google."
            }
            is NoCredentialException -> {
                "Không tìm thấy tài khoản Google. Hãy thêm tài khoản Google trên thiết bị rồi thử lại."
            }
            is FirebaseNetworkException -> {
                "Không có kết nối mạng. Vui lòng kiểm tra Internet và thử lại."
            }
            is FirebaseTooManyRequestsException -> {
                "Bạn đã thử quá nhiều lần. Vui lòng thử lại sau."
            }
            is FirebaseAuthUserCollisionException -> {
                "Tài khoản Google này đã được sử dụng. Hãy đăng xuất tài khoản khách rồi đăng nhập bằng Google."
            }
            is FirebaseAuthException -> {
                parseFirebaseAuthError(error)
            }
            else -> {
                error.localizedMessage ?: "Không thể đăng nhập. Vui lòng thử lại."
            }
        }
    }

    private fun parseFirebaseAuthError(error: FirebaseAuthException): String {
        return when (error.errorCode) {
            "ERROR_OPERATION_NOT_ALLOWED" -> "Phương thức đăng nhập chưa được bật trong Firebase."
            "ERROR_USER_DISABLED" -> "Tài khoản này đã bị vô hiệu hóa."
            "ERROR_INVALID_CREDENTIAL" -> "Thông tin đăng nhập không hợp lệ. Vui lòng thử lại."
            else -> error.localizedMessage ?: "Đăng nhập thất bại. Vui lòng thử lại."
        }
    }
}
