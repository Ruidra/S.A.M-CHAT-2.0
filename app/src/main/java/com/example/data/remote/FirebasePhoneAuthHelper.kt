package com.example.data.remote

import android.app.Activity
import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import java.util.concurrent.TimeUnit

private const val TAG = "FirebasePhoneAuth"

/**
 * Safe wrapper around Firebase Phone Auth so uninitialized Firebase,
 * disabled providers, canceled reCAPTCHA flows, missing Play Services,
 * or API 27 edge cases never crash AuthScreen.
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
                        val code = (e as? FirebaseAuthException)?.errorCode.orEmpty()
                        val msg = e.message.orEmpty()
                        when {
                            code == "ERROR_OPERATION_NOT_ALLOWED" || msg.contains("17006") -> {
                                Log.w(
                                    TAG,
                                    "Phone sign-in provider is disabled in Firebase Console (code=$code). " +
                                        "Enable Authentication -> Sign-in method -> Phone.",
                                )
                            }
                            code == "ERROR_WEB_CONTEXT_CANCELED" || msg.contains("canceled", ignoreCase = true) -> {
                                Log.w(TAG, "Phone verification reCAPTCHA check was canceled by user (code=$code).")
                            }
                            else -> {
                                Log.e(TAG, "Phone verification failed (code=${code.ifBlank { "unknown" }})", e)
                            }
                        }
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

    fun signInWithCredential(
        context: Context,
        credential: PhoneAuthCredential,
        onSuccess: () -> Unit,
        onFailure: (Exception) -> Unit,
    ) {
        val auth = getAuthOrNull(context)
        if (auth == null) {
            onFailure(IllegalStateException("Firebase Auth is unavailable on this device"))
            return
        }
        try {
            auth.signInWithCredential(credential)
                .addOnSuccessListener { onSuccess() }
                .addOnFailureListener { e -> onFailure(e) }
        } catch (t: Throwable) {
            Log.e(TAG, "signInWithCredential threw unexpectedly", t)
            val ex = if (t is Exception) t else RuntimeException(t.message ?: "Sign-in error", t)
            onFailure(ex)
        }
    }

    fun describePhoneAuthError(error: Exception): String {
        if (error is FirebaseNetworkException) {
            return "Network error while contacting Firebase Auth. Check your internet connection or use Test OTP (123456)."
        }
        val authCode = (error as? FirebaseAuthException)?.errorCode.orEmpty()
        val raw = error.message.orEmpty()
        return when {
            authCode == "ERROR_OPERATION_NOT_ALLOWED" || raw.contains("17006") ->
                "Phone sign-in is disabled in Firebase Console. Enable Authentication → Sign-in method → Phone, or tap \"Use Test OTP Code (123456)\" below."
            authCode == "ERROR_WEB_CONTEXT_CANCELED" || raw.contains("canceled", ignoreCase = true) ->
                "Verification was canceled before completing reCAPTCHA. Please try again or tap \"Use Test OTP Code (123456)\" below."
            authCode == "ERROR_CAPTCHA_CHECK_FAILED" || authCode == "ERROR_MISSING_APP_CREDENTIAL" ->
                "App verification (Play Integrity / reCAPTCHA) failed. Verify SHA-1/SHA-256 and reCAPTCHA config in Firebase Console, or use Test OTP (123456)."
            authCode == "ERROR_APP_NOT_AUTHORIZED" ->
                "This app build is not authorized in Firebase Auth. Add your debug/release SHA-1 & SHA-256 fingerprints in Firebase Console."
            authCode == "ERROR_INVALID_PHONE_NUMBER" ->
                "Invalid phone number. Enter a valid number in E.164 format (e.g. +8801712345678)."
            authCode == "ERROR_TOO_MANY_REQUESTS" || authCode == "ERROR_QUOTA_EXCEEDED" ->
                "SMS quota or rate limit reached. Wait a bit or use a Firebase test number / Test OTP (123456)."
            authCode == "ERROR_INVALID_VERIFICATION_CODE" ->
                "The 6-digit OTP code is incorrect. Please check and try again."
            authCode == "ERROR_SESSION_EXPIRED" ->
                "The verification code expired. Request a new SMS code."
            else ->
                error.localizedMessage ?: "SMS verification failed. Tap \"Use Test OTP Code (123456)\" to continue in test mode."
        }
    }
}
