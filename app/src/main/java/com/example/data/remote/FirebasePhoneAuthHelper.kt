package com.example.data.remote

import android.app.Activity
import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import java.util.concurrent.TimeUnit

private const val TAG = "FirebasePhoneAuth"

/**
 * Safe wrapper around Firebase Phone Auth so uninitialized Firebase,
 * missing Play Services, or API 27 edge cases never crash AuthScreen.
 */
class FirebasePhoneAuthHelper {

    private fun getAuthOrNull(context: Context): FirebaseAuth? {
        return try {
            if (FirebaseApp.getApps(context).isEmpty()) {
                Log.w(TAG, "FirebaseApp is not initialized; phone auth unavailable.")
                return null
            }
            FirebaseAuth.getInstance()
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to obtain FirebaseAuth instance", t)
            null
        }
    }

    fun isAvailable(context: Context): Boolean = getAuthOrNull(context) != null

    fun verifyPhoneNumber(
        activity: Activity,
        phoneE164: String,
        onCodeSent: (verificationId: String) -> Unit,
        onVerificationCompleted: (credential: PhoneAuthCredential) -> Unit,
        onVerificationFailed: (Exception) -> Unit,
    ) {
        val auth = getAuthOrNull(activity)
        if (auth == null) {
            onVerificationFailed(IllegalStateException("Firebase Auth is unavailable on this device"))
            return
        }

        try {
            // Firebase Auth Test Phone Numbers (e.g. +1 650 555 XXXX with code 123456) do not incur SMS carrier costs.
            val options = PhoneAuthOptions.newBuilder(auth)
                .setPhoneNumber(phoneE164)
                .setTimeout(60L, TimeUnit.SECONDS)
                .setActivity(activity)
                .setCallbacks(object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
                    override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                        Log.d(TAG, "Phone verification completed automatically")
                        onVerificationCompleted(credential)
                    }

                    override fun onVerificationFailed(e: FirebaseException) {
                        Log.e(TAG, "Phone verification failed", e)
                        onVerificationFailed(e)
                    }

                    override fun onCodeSent(
                        verificationId: String,
                        token: PhoneAuthProvider.ForceResendingToken,
                    ) {
                        Log.d(TAG, "SMS OTP code sent successfully")
                        onCodeSent(verificationId)
                    }
                })
                .build()

            PhoneAuthProvider.verifyPhoneNumber(options)
        } catch (t: Throwable) {
            Log.e(TAG, "PhoneAuthProvider.verifyPhoneNumber threw unexpectedly", t)
            val ex = if (t is Exception) t else RuntimeException(t.message ?: "Phone verification error", t)
            onVerificationFailed(ex)
        }
    }

    fun verifyOtp(verificationId: String, code: String): PhoneAuthCredential {
        return PhoneAuthProvider.getCredential(verificationId, code)
    }
}
