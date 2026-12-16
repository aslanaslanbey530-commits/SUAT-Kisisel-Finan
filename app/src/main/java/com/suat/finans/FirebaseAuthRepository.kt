package com.suat.finans

import android.app.Activity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import java.util.concurrent.TimeUnit

/**
 * Firebase Authentication operations for SUAT Finans.
 * Email/password account creation and email verification are separate steps.
 * Phone verification links the verified phone credential to the signed-in user,
 * preventing accidental creation of a second account.
 */
class FirebaseAuthRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    fun register(
        email: String,
        password: String,
        onResult: (Result<Unit>) -> Unit
    ) {
        auth.createUserWithEmailAndPassword(email.trim(), password)
            .addOnSuccessListener { result ->
                result.user?.sendEmailVerification()
                    ?.addOnSuccessListener { onResult(Result.success(Unit)) }
                    ?.addOnFailureListener { onResult(Result.failure(it)) }
                    ?: onResult(Result.failure(IllegalStateException("Firebase kullanıcı oluşturulamadı.")))
            }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }

    fun signIn(
        email: String,
        password: String,
        onResult: (Result<Boolean>) -> Unit
    ) {
        auth.signInWithEmailAndPassword(email.trim(), password)
            .addOnSuccessListener {
                val user = auth.currentUser
                if (user == null) {
                    onResult(Result.failure(IllegalStateException("Oturum açılamadı.")))
                } else {
                    user.reload().addOnCompleteListener { reload ->
                        if (!reload.isSuccessful) {
                            onResult(Result.failure(reload.exception ?: IllegalStateException("Hesap durumu kontrol edilemedi.")))
                        } else {
                            onResult(Result.success(user.isEmailVerified))
                        }
                    }
                }
            }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }

    fun resendEmailVerification(onResult: (Result<Unit>) -> Unit) {
        val user = auth.currentUser
        if (user == null) {
            onResult(Result.failure(IllegalStateException("Önce hesabınıza giriş yapmalısınız.")))
            return
        }
        user.sendEmailVerification()
            .addOnSuccessListener { onResult(Result.success(Unit)) }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }

    fun refreshEmailVerification(onResult: (Result<Boolean>) -> Unit) {
        val user = auth.currentUser
        if (user == null) {
            onResult(Result.failure(IllegalStateException("Oturum bulunamadı.")))
            return
        }
        user.reload().addOnSuccessListener {
            onResult(Result.success(auth.currentUser?.isEmailVerified == true))
        }.addOnFailureListener { onResult(Result.failure(it)) }
    }

    fun sendPasswordReset(email: String, onResult: (Result<Unit>) -> Unit) {
        auth.sendPasswordResetEmail(email.trim())
            .addOnSuccessListener { onResult(Result.success(Unit)) }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }

    fun startPhoneVerification(
        activity: Activity,
        phoneNumber: String,
        callbacks: PhoneAuthProvider.OnVerificationStateChangedCallbacks
    ) {
        val options = PhoneAuthOptions.newBuilder(auth)
            .setPhoneNumber(phoneNumber.trim())
            .setTimeout(60L, TimeUnit.SECONDS)
            .setActivity(activity)
            .setCallbacks(callbacks)
            .build()
        PhoneAuthProvider.verifyPhoneNumber(options)
    }

    fun linkVerifiedPhone(
        verificationId: String,
        smsCode: String,
        onResult: (Result<Unit>) -> Unit
    ) {
        val user = auth.currentUser
        if (user == null) {
            onResult(Result.failure(IllegalStateException("Telefonu bağlamak için önce hesabınıza giriş yapmalısınız.")))
            return
        }
        val credential: PhoneAuthCredential = PhoneAuthProvider.getCredential(verificationId, smsCode.trim())
        user.linkWithCredential(credential)
            .addOnSuccessListener { onResult(Result.success(Unit)) }
            .addOnFailureListener { error ->
                val message = if (error is FirebaseAuthUserCollisionException) {
                    "Bu telefon numarası başka bir SUAT Finans hesabına bağlı."
                } else if (error is FirebaseAuthInvalidCredentialsException) {
                    "SMS doğrulama kodu geçersiz veya süresi dolmuş."
                } else null
                onResult(Result.failure(if (message == null) error else IllegalStateException(message, error)))
            }
    }

    fun signOut() = auth.signOut()
}
