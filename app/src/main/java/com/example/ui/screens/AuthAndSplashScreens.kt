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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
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
    onLogin: (name: String, handle: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val sam = LocalSamColors.current
    var name by rememberSaveable { mutableStateOf("") }
    var handle by rememberSaveable { mutableStateOf("") }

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
                        text = stringResource(R.string.auth_subtitle),
                        fontSize = 15.sp,
                        color = sam.textMuted,
                        textAlign = TextAlign.Center,
                    )

                    OutlinedTextField(
                        value = name,
                        onValueChange = { if (it.length <= 30) name = it },
                        label = { Text(stringResource(R.string.auth_name_label)) },
                        placeholder = { Text(stringResource(R.string.auth_name_placeholder)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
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
                        value = handle,
                        onValueChange = { if (it.length <= 30) handle = it },
                        label = { Text(stringResource(R.string.auth_id_label)) },
                        placeholder = { Text(stringResource(R.string.auth_id_placeholder)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { onLogin(name, handle) }),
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
                            .testTag("login_id_input"),
                    )

                    Button(
                        onClick = { onLogin(name, handle) },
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
                            text = stringResource(R.string.auth_start_button),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    Text(
                        text = stringResource(R.string.auth_note),
                        fontSize = 12.sp,
                        color = sam.textMuted,
                        textAlign = TextAlign.Center,
                        lineHeight = 18.sp,
                    )
                }
            }
        }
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
