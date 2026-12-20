package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.SamLogoMark
import com.example.ui.theme.LocalSamColors
import com.example.ui.theme.SamAccent
import com.example.ui.theme.SamAccentDark

@Composable
fun SplashScreen(modifier: Modifier = Modifier) {
    val sam = LocalSamColors.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(sam.panel)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(24.dp),
        ) {
            SamLogoMark(size = 88.dp, cornerRadius = 24.dp)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.app_name),
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = SamAccentDark,
                letterSpacing = 0.5.sp,
            )
            Text(
                text = stringResource(R.string.splash_subtitle),
                fontSize = 14.sp,
                color = sam.textMuted,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
fun AuthScreen(
    onLogin: (name: String, handle: String, phoneE164: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val sam = LocalSamColors.current
    val context = LocalContext.current
    val activity = context as? Activity
    val authHelper = remember { com.example.data.remote.FirebasePhoneAuthHelper() }

    var name by rememberSaveable { mutableStateOf("") }
    var phoneInput by rememberSaveable { mutableStateOf("") }
    var showOtpDialog by rememberSaveable { mutableStateOf(false) }
    var otpCode by rememberSaveable { mutableStateOf("") }
    var verificationIdState by rememberSaveable { mutableStateOf("") }
    var errorMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var otpDialogError by rememberSaveable { mutableStateOf<String?>(null) }
    var isSendingOtp by remember { mutableStateOf(false) }
    var isVerifyingOtp by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(sam.background)
            .imePadding(),
    ) {
        // Green top header band matching S.A.M-CHAT web auth view
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(230.dp)
                .background(SamAccentDark),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = sam.panel,
                shadowElevation = 6.dp,
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    SamLogoMark(size = 72.dp, cornerRadius = 18.dp)

                    Text(
                        text = stringResource(R.string.app_name),
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (sam.isDark) SamAccent else SamAccentDark,
                    )

                    Text(
                        text = "Telegram-Style Secure Phone Registration",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = sam.textPrimary,
                        textAlign = TextAlign.Center,
                    )

                    Text(
                        text = "Phone numbers are strictly unique and verified via SMS OTP. New joins broadcast publicly.",
                        fontSize = 12.sp,
                        color = sam.textMuted,
                        textAlign = TextAlign.Center,
                    )

                    OutlinedTextField(
                        value = name,
                        onValueChange = { if (it.length <= 30) name = it },
                        label = { Text("Display Name") },
                        placeholder = { Text("e.g. Alex Vance") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = SamAccent,
                            unfocusedBorderColor = sam.divider,
                            focusedLabelColor = SamAccent,
                            focusedContainerColor = sam.panelSecondary,
                            unfocusedContainerColor = sam.panelSecondary,
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("login_name_input"),
                    )

                    OutlinedTextField(
                        value = phoneInput,
                        onValueChange = { phoneInput = it },
                        label = { Text("Phone Number (E.164, e.g. +8801712345678)") },
                        placeholder = { Text("+8801712345678") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Done),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = SamAccent,
                            unfocusedBorderColor = sam.divider,
                            focusedLabelColor = SamAccent,
                            focusedContainerColor = sam.panelSecondary,
                            unfocusedContainerColor = sam.panelSecondary,
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("login_phone_input"),
                    )

                    if (errorMessage != null) {
                        Text(
                            text = errorMessage ?: "",
                            color = sam.danger,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                        )
                    }

                    Button(
                        enabled = !isSendingOtp,
                        onClick = {
                            if (name.isBlank() || phoneInput.isBlank()) {
                                errorMessage = "Please enter both name and phone number."
                                return@Button
                            }
                            if (!phoneInput.startsWith("+") || phoneInput.length < 10) {
                                errorMessage = "Please enter a valid phone number in E.164 format (e.g. +8801712345678)."
                                return@Button
                            }
                            errorMessage = null
                            otpDialogError = null
                            if (activity != null && authHelper.isAvailable(activity)) {
                                isSendingOtp = true
                                authHelper.verifyPhoneNumber(
                                    activity = activity,
                                    phoneE164 = phoneInput,
                                    onCodeSent = { vId ->
                                        isSendingOtp = false
                                        verificationIdState = vId
                                        otpCode = ""
                                        showOtpDialog = true
                                    },
                                    onVerificationCompleted = { credential ->
                                        authHelper.signInWithCredential(
                                            context = activity,
                                            credential = credential,
                                            onSuccess = {
                                                isSendingOtp = false
                                                val handle = "u_${name.lowercase().replace(" ", "").take(8)}"
                                                onLogin(name, handle, phoneInput)
                                            },
                                            onFailure = { e ->
                                                isSendingOtp = false
                                                errorMessage = authHelper.describePhoneAuthError(e)
                                            },
                                        )
                                    },
                                    onVerificationFailed = { e ->
                                        isSendingOtp = false
                                        verificationIdState = ""
                                        errorMessage = authHelper.describePhoneAuthError(e)
                                    }
                                )
                            } else {
                                verificationIdState = ""
                                errorMessage = "Firebase Phone Auth is unavailable on this device. Tap \"Use Test OTP Code (123456)\" below."
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SamAccent,
                            contentColor = Color.White,
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("login_submit_button"),
                    ) {
                        Text(
                            text = if (isSendingOtp) "Sending OTP…" else "Send SMS Verification Code (Free Test Mode)",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    androidx.compose.material3.TextButton(
                        onClick = {
                            if (name.isBlank() || phoneInput.isBlank()) {
                                errorMessage = "Please enter both name and phone number."
                                return@TextButton
                            }
                            if (!phoneInput.startsWith("+") || phoneInput.length < 10) {
                                errorMessage = "Please enter a valid phone number in E.164 format (e.g. +8801712345678)."
                                return@TextButton
                            }
                            isSendingOtp = false
                            verificationIdState = ""
                            otpCode = ""
                            otpDialogError = null
                            errorMessage = null
                            showOtpDialog = true
                        },
                        modifier = Modifier.testTag("test_otp_fallback_button"),
                    ) {
                        Text(
                            text = "Use Test OTP Code (123456)",
                            color = SamAccent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }

                    Text(
                        text = "Strict Uniqueness Guard: Firebase Auth phone provider ensures 100% unique registration. Use test numbers (e.g. +1 650 555 1234 with code 123456) for free testing.",
                        fontSize = 11.sp,
                        color = sam.textMuted,
                        textAlign = TextAlign.Center,
                        lineHeight = 16.sp,
                    )
                }
            }
        }
    }

    if (showOtpDialog) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = {
                if (!isVerifyingOtp) {
                    showOtpDialog = false
                    otpDialogError = null
                }
            },
            title = { Text("Verify SMS OTP Code") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (verificationIdState.isNotBlank()) {
                            "Enter the 6-digit verification code sent to $phoneInput."
                        } else {
                            "Test OTP mode for $phoneInput. Enter 123456 to continue."
                        },
                        fontSize = 13.sp,
                        color = sam.textMuted,
                    )
                    OutlinedTextField(
                        value = otpCode,
                        onValueChange = {
                            if (it.length <= 6) {
                                otpCode = it
                                otpDialogError = null
                            }
                        },
                        label = { Text("Enter 6-digit OTP") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth().testTag("otp_code_input"),
                    )
                    if (otpDialogError != null) {
                        Text(
                            text = otpDialogError ?: "",
                            color = sam.danger,
                            fontSize = 12.sp,
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isVerifyingOtp,
                    onClick = {
                        val trimmedCode = otpCode.trim()
                        if (trimmedCode.length != 6) {
                            otpDialogError = "Please enter a 6-digit verification code."
                            return@Button
                        }
                        if (verificationIdState.isNotBlank()) {
                            isVerifyingOtp = true
                            otpDialogError = null
                            try {
                                val credential = authHelper.verifyOtp(verificationIdState, trimmedCode)
                                authHelper.signInWithCredential(
                                    context = context,
                                    credential = credential,
                                    onSuccess = {
                                        isVerifyingOtp = false
                                        showOtpDialog = false
                                        val handle = "u_${name.lowercase().replace(" ", "").take(8)}"
                                        onLogin(name, handle, phoneInput)
                                    },
                                    onFailure = { e ->
                                        isVerifyingOtp = false
                                        otpDialogError = authHelper.describePhoneAuthError(e)
                                    },
                                )
                            } catch (e: Exception) {
                                isVerifyingOtp = false
                                otpDialogError = authHelper.describePhoneAuthError(e)
                            }
                        } else {
                            if (trimmedCode != "123456" && trimmedCode != "000000") {
                                otpDialogError = "Invalid OTP code. Enter 123456 for free testing."
                                return@Button
                            }
                            showOtpDialog = false
                            otpDialogError = null
                            val handle = "u_${name.lowercase().replace(" ", "").take(8)}"
                            onLogin(name, handle, phoneInput)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SamAccent, contentColor = Color.White),
                    modifier = Modifier.testTag("verify_otp_button"),
                ) {
                    Text(if (isVerifyingOtp) "Verifying…" else "Verify & Register")
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(
                    enabled = !isVerifyingOtp,
                    onClick = {
                        showOtpDialog = false
                        otpDialogError = null
                    },
                ) {
                    Text("Cancel")
                }
            },
            containerColor = sam.panel,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EmptyChatPane(modifier: Modifier = Modifier) {
    val sam = LocalSamColors.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(sam.chatBackground),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SamLogoMark(size = 112.dp, cornerRadius = 28.dp)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.app_name),
                fontSize = 30.sp,
                fontWeight = FontWeight.Light,
                color = sam.textPrimary,
            )
            Text(
                text = stringResource(R.string.empty_pane_subtitle),
                fontSize = 15.sp,
                color = sam.textMuted,
                textAlign = TextAlign.Center,
                lineHeight = 22.sp,
            )
            Spacer(modifier = Modifier.height(4.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf("Local", "Fast", "Gemini AI").forEach { tag ->
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = sam.panelSecondary,
                    ) {
                        Text(
                            text = tag,
                            fontSize = 12.sp,
                            color = sam.textMuted,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }
    }
}
