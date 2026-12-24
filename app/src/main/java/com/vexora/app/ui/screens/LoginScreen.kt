package com.vexora.app.ui.screens

import com.vexora.app.R

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.vexora.app.core.model.Validators
import com.vexora.app.ui.AppUiState
import com.vexora.app.ui.components.GradientButton
import com.vexora.app.ui.components.MessageBanner
import com.vexora.app.ui.components.OrDivider
import com.vexora.app.ui.components.VexoraTextField
import com.vexora.app.ui.theme.VexoraColors
import kotlinx.coroutines.launch

@Composable
fun LoginScreen(
    state: AppUiState,
    googleWebClientId: String,
    onBack: () -> Unit,
    onLogin: (String, String) -> Unit,
    onGoogleToken: (String) -> Unit,
    onForgotPassword: (String) -> Unit,
    onCreateCompany: () -> Unit,
    onError: (String) -> Unit
) {
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var emailError by remember { mutableStateOf<String?>(null) }
    var passwordError by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    Column(
        // imePadding: targetSdk 36 edge-to-edge means the keyboard would
        // otherwise cover the focused field (e.g. password on step 3).
        Modifier.fillMaxSize().background(VexoraColors.Background)
            .imePadding()
            .verticalScroll(rememberScrollState())
    ) {
        AuthTopBar(
            title = stringResource(R.string.auth_welcome_back),
            subtitle = stringResource(R.string.auth_login_subtitle),
            onBack = onBack
        )

        Column(Modifier.padding(horizontal = 24.dp, vertical = 24.dp)) {
            MessageBanner(state.error, isError = true)
            if (state.error != null) Spacer(Modifier.height(14.dp))
            MessageBanner(state.info, isError = false)
            if (state.info != null) Spacer(Modifier.height(14.dp))

            VexoraTextField(
                value = email, onValueChange = { email = it; emailError = null },
                label = stringResource(R.string.common_email_address), icon = Icons.Filled.Email,
                keyboardType = KeyboardType.Email, error = emailError,
                placeholder = stringResource(R.string.auth_email_hint)
            )
            Spacer(Modifier.height(16.dp))
            VexoraTextField(
                value = password, onValueChange = { password = it; passwordError = null },
                label = stringResource(R.string.common_password), icon = Icons.Filled.Lock,
                keyboardType = KeyboardType.Password, isPassword = true,
                error = passwordError
            )
            Row(Modifier.fillMaxWidth()) {
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { onForgotPassword(email.trim()) }) {
                    Text(stringResource(R.string.auth_forgot_password), color = VexoraColors.ElectricBlue, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(8.dp))
            GradientButton(
                text = stringResource(R.string.auth_login),
                loading = state.loading,
                onClick = {
                    emailError = if (Validators.isValidEmail(email)) null else "Enter a valid email address."
                    passwordError = if (password.isNotEmpty()) null else "Enter your password."
                    if (emailError == null && passwordError == null) {
                        onLogin(email.trim(), password)
                    }
                }
            )
            Spacer(Modifier.height(22.dp))
            OrDivider()
            Spacer(Modifier.height(22.dp))

            // Google Sign-In via Credential Manager -> Firebase Auth credential.
            Box(
                Modifier.fillMaxWidth().height(56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White)
                    .border(1.dp, VexoraColors.Silver, RoundedCornerShape(16.dp))
                    .clickable(enabled = !state.loading) {
                        if (!state.firebaseConfigured || googleWebClientId.isBlank()) {
                            onError(context.getString(R.string.auth_google_setup_note))
                        } else {
                            scope.launch {
                                try {
                                    val option = GetGoogleIdOption.Builder()
                                        .setFilterByAuthorizedAccounts(false)
                                        .setServerClientId(googleWebClientId)
                                        .build()
                                    val request = GetCredentialRequest.Builder()
                                        .addCredentialOption(option)
                                        .build()
                                    val result = CredentialManager.create(context)
                                        .getCredential(context, request)
                                    val googleCredential =
                                        GoogleIdTokenCredential.createFrom(result.credential.data)
                                    onGoogleToken(googleCredential.idToken)
                                } catch (e: GetCredentialCancellationException) {
                                    // User dismissed the sheet - stay silent.
                                } catch (e: GetCredentialException) {
                                    onError("Google Sign-In failed: ${e.localizedMessage ?: "please try again."}")
                                } catch (e: Exception) {
                                    onError("Google Sign-In failed: ${e.localizedMessage ?: "please try again."}")
                                }
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(26.dp).clip(CircleShape)
                            .background(Color(0xFFF1F4FA)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("G", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = Color(0xFF4285F4))
                    }
                    Spacer(Modifier.size(12.dp))
                    Text(
                        stringResource(R.string.auth_continue_google),
                        style = MaterialTheme.typography.labelLarge, color = VexoraColors.Ink
                    )
                }
            }

            Spacer(Modifier.height(26.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.weight(1f))
                Text(stringResource(R.string.auth_new_to_vexora) + "  ", color = VexoraColors.Muted)
                Text(
                    stringResource(R.string.auth_create_company), color = VexoraColors.ElectricBlue,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable { onCreateCompany() }
                )
                Spacer(Modifier.weight(1f))
            }
        }
    }
}
