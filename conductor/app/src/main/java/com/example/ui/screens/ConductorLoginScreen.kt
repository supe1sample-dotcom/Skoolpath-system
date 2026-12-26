package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.ui.theme.SkoolColors

@Composable
fun ConductorLoginScreen(
    isProcessing: Boolean,
    errorMessage: String?,
    onClearError: () -> Unit,
    onLogin: (school:String,username: String, password: String) -> Unit,
) {
    var school by rememberSaveable { mutableStateOf("") }
    var username by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }

    var showForgotDialog by remember { mutableStateOf(false) }

    val displayedError = localError ?: errorMessage

    fun attemptLogin() {
        val cleanUser = username.trim()
        val cleanPass = password
        if (school.isBlank() || cleanUser.isEmpty() || cleanPass.isEmpty()) {
            localError = when {
                school.isBlank() -> "School code is required."
                cleanUser.isEmpty() -> "Username is required."
                else -> "Password is required."
            }
            return
        }
        localError = null
        onClearError()
        onLogin(school.trim(),cleanUser, cleanPass)
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(SkoolColors.Background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .widthIn(max = 430.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 24.dp)
        ) {
            // Brand Header
            Surface(
                color = SkoolColors.Primary,
                contentColor = SkoolColors.OnPrimary,
                shape = RoundedCornerShape(20.dp),
                shadowElevation = 2.dp,
                modifier = Modifier.size(56.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.DirectionsBus,
                        contentDescription = "SkoolPath Conductor",
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "SkoolPath Conductor",
                style = MaterialTheme.typography.headlineLarge,
                color = SkoolColors.OnSurface,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Oakridge Intl. School · Bus Attendance",
                style = MaterialTheme.typography.bodyMedium,
                color = SkoolColors.OnSurfaceSubtle,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Login Card
            Surface(
                color = SkoolColors.Surface,
                contentColor = SkoolColors.OnSurface,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, SkoolColors.Border),
                shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.padding(20.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Sign in",
                            style = MaterialTheme.typography.headlineMedium,
                            color = SkoolColors.OnSurface
                        )
                        Text(
                            text = "Enter your username and password to start your shift.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SkoolColors.OnSurfaceSubtle
                        )
                    }

                    if (!displayedError.isNullOrEmpty()) {
                        Surface(
                            color = SkoolColors.ErrorTint,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, SkoolColors.Border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("login_error_banner")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Error,
                                    contentDescription = "Error",
                                    tint = SkoolColors.OnErrorTint,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = displayedError,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SkoolColors.OnErrorTint
                                )
                            }
                        }
                    }

                    OutlinedTextField(value=school,onValueChange={school=it},label={Text("School code")},singleLine=true,
                        modifier=Modifier.fillMaxWidth().testTag("login_school_input"))
                    // School-issued username
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Username",
                            style = MaterialTheme.typography.labelMedium,
                            color = SkoolColors.OnSurface
                        )
                        OutlinedTextField(
                            value = username,
                            onValueChange = {
                                username = it
                                localError = null
                                onClearError()
                            },
                            singleLine = true,
                            placeholder = {
                                Text(
                                    text = "Username (e.g. con-01)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = SkoolColors.OnSurfaceSubtle
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Person,
                                    contentDescription = null,
                                    tint = SkoolColors.OnSurfaceSubtle,
                                    modifier = Modifier.size(20.dp)
                                )
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Text, imeAction = ImeAction.Next),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = SkoolColors.Surface,
                                unfocusedContainerColor = SkoolColors.SurfaceSubtle,
                                focusedBorderColor = SkoolColors.Secondary,
                                unfocusedBorderColor = SkoolColors.Border,
                                focusedTextColor = SkoolColors.OnSurface,
                                unfocusedTextColor = SkoolColors.OnSurface
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("login_username_input")
                        )
                    }

                    // Password
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Password",
                                style = MaterialTheme.typography.labelMedium,
                                color = SkoolColors.OnSurface
                            )
                            Text(
                                text = "Forgot password?",
                                style = MaterialTheme.typography.labelMedium,
                                color = SkoolColors.Secondary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { showForgotDialog = true }
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                                    .testTag("forgot_password_button")
                            )
                        }
                        OutlinedTextField(
                            value = password,
                            onValueChange = {
                                password = it
                                localError = null
                                onClearError()
                            },
                            singleLine = true,
                            placeholder = {
                                Text(
                                    text = "Enter password",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = SkoolColors.OnSurfaceSubtle
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = null,
                                    tint = SkoolColors.OnSurfaceSubtle,
                                    modifier = Modifier.size(20.dp)
                                )
                            },
                            trailingIcon = {
                                IconButton(
                                    onClick = { passwordVisible = !passwordVisible },
                                    modifier = Modifier.testTag("toggle_password_visibility")
                                ) {
                                    Icon(
                                        imageVector = if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                        contentDescription = if (passwordVisible) "Hide password" else "Show password",
                                        tint = SkoolColors.OnSurfaceSubtle,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            },
                            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(onDone = { attemptLogin() }),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = SkoolColors.Surface,
                                unfocusedContainerColor = SkoolColors.SurfaceSubtle,
                                focusedBorderColor = SkoolColors.Secondary,
                                unfocusedBorderColor = SkoolColors.Border,
                                focusedTextColor = SkoolColors.OnSurface,
                                unfocusedTextColor = SkoolColors.OnSurface
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("login_password_input")
                        )
                    }

                    // Login button
                    Button(
                        onClick = { attemptLogin() },
                        enabled = !isProcessing,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SkoolColors.Primary,
                            contentColor = SkoolColors.OnPrimary,
                            disabledContainerColor = SkoolColors.Disabled,
                            disabledContentColor = SkoolColors.OnDisabled
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("login_button")
                    ) {
                        if (isProcessing) {
                            CircularProgressIndicator(
                                color = SkoolColors.OnPrimary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Login,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            text = "Login",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "Login → Dashboard → Start Trip → Attendance → End Trip",
                style = MaterialTheme.typography.bodySmall,
                color = SkoolColors.OnSurfaceSubtle,
                textAlign = TextAlign.Center
            )
        }
    }

    if (showForgotDialog) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest={showForgotDialog=false},
            title={Text("Forgot password")},
            text={Text("Contact your school transport administrator to reset your account password.")},
            confirmButton={androidx.compose.material3.TextButton(onClick={showForgotDialog=false}){Text("Close")}}
        )
    }
}
