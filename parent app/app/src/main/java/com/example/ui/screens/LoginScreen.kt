package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.pressScale
import com.example.ui.components.rememberAppHaptics
import com.example.ui.theme.SafeRideTheme
import kotlinx.coroutines.launch

@Composable
fun LoginScreen(
    isSubmitting:Boolean, message:String, onLogin:(String,String,String)->Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val extended = SafeRideTheme.extendedColors
    

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.navigationBarsPadding()
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            Surface(
                modifier = Modifier.size(64.dp),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primary
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.DirectionsBus,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(34.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.login_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = extended.mutedText,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(24.dp))

            StudentVerificationCard(
                cardTitle = stringResource(R.string.login_button),
                submitButtonLabel = stringResource(R.string.login_button),
                admissionPlaceholder = stringResource(R.string.admission_number_hint),

                snackbarHostState = snackbarHostState,
                tagPrefix = "login",
                isSubmitting = isSubmitting,
                requirePassword=true, notice=message, onSubmit=onLogin

            )

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
fun StudentVerificationCard(
    cardTitle: String,
    submitButtonLabel: String,
    admissionPlaceholder: String,

    snackbarHostState: SnackbarHostState,
    tagPrefix: String,
    isSubmitting: Boolean = false,
    requirePassword:Boolean=false, notice:String="", onSubmit:(String,String,String)->Unit,
    modifier: Modifier = Modifier
) {
    var schoolCode by rememberSaveable(tagPrefix) { mutableStateOf("") }
    var admissionNumber by rememberSaveable(tagPrefix) { mutableStateOf("") }
    var password by remember(tagPrefix) { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }

    var schoolCodeError by remember { mutableStateOf<Int?>(null) }
    var admissionError by remember { mutableStateOf<Int?>(null) }
    var passwordError by remember { mutableStateOf<Int?>(null) }

    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val passwordFocusRequester = remember { FocusRequester() }
    val haptics = rememberAppHaptics()
    val extended = SafeRideTheme.extendedColors

    fun submitForm() {
        if (isSubmitting) return
        val cleanSchool = schoolCode.trim()
        val cleanAdmission = admissionNumber.trim()
        val enteredPassword = password

        schoolCodeError = if (cleanSchool.isEmpty()) R.string.error_school_code_required else null
        admissionError = if (cleanAdmission.isEmpty()) R.string.error_admission_required else null
        passwordError = if(requirePassword && password.isBlank()) R.string.error_password_invalid else null

        if (schoolCodeError == null && admissionError == null && passwordError == null) {
            haptics.confirm()
            focusManager.clearFocus()
            onSubmit(cleanSchool,cleanAdmission,enteredPassword)
        } else {
            haptics.reject()
        }
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 460.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = cardTitle,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )

            }

            OutlinedTextField(
                value = schoolCode,
                onValueChange = {
                    schoolCode = it
                    if (schoolCodeError != null) schoolCodeError = null
                },
                label = { Text(stringResource(R.string.school_code_label)) },
                placeholder = { Text(stringResource(R.string.school_code_hint)) },
                leadingIcon = { Icon(Icons.Default.Apartment, contentDescription = null) },
                isError = schoolCodeError != null,
                supportingText = schoolCodeError?.let { err -> { Text(stringResource(err)) } },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Characters,
                    imeAction = ImeAction.Next
                ),
                keyboardActions = KeyboardActions(
                    onNext = { focusManager.moveFocus(FocusDirection.Down) }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("${tagPrefix}_school_code_input")
            )

            OutlinedTextField(
                value = admissionNumber,
                onValueChange = {
                    admissionNumber = it
                    if (admissionError != null) admissionError = null
                },
                label = { Text(stringResource(R.string.admission_number_label)) },
                placeholder = { Text(admissionPlaceholder) },
                leadingIcon = { Icon(Icons.Default.Badge, contentDescription = null) },
                isError = admissionError != null,
                supportingText = admissionError?.let { err -> { Text(stringResource(err)) } },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Characters,
                    imeAction = ImeAction.Next
                ),
                keyboardActions = KeyboardActions(
                    onNext = { if(requirePassword)passwordFocusRequester.requestFocus() else submitForm() }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("${tagPrefix}_admission_input")
            )

            if(requirePassword){
            OutlinedTextField(
                value = password,
                onValueChange = { input ->
                    password = input
                    if (passwordError != null) passwordError = null
                },
                label = { Text(stringResource(R.string.password_label)) },
                placeholder = { Text(stringResource(R.string.password_hint)) },
                visualTransformation = if (visible) androidx.compose.ui.text.input.VisualTransformation.None else androidx.compose.ui.text.input.PasswordVisualTransformation(),
                trailingIcon = {
                    androidx.compose.material3.TextButton(onClick = { visible = !visible }) {
                        Text(if (visible) "Hide" else "Show")
                    }
                },
                isError = passwordError != null,
                supportingText = passwordError?.let { err -> { Text(stringResource(err)) } },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        submitForm()
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(passwordFocusRequester)
                    .testTag("${tagPrefix}_password_input")
            )
            }
            Spacer(modifier = Modifier.height(4.dp))

            Button(
                onClick = { submitForm() },
                enabled = !isSubmitting,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .pressScale(enabled = !isSubmitting)
                    .testTag("${tagPrefix}_submit_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Text(
                        text = submitButtonLabel,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            Text(
                text = notice.ifBlank { if(!requirePassword)"Choose a student already linked by your school." else "Use the password supplied by your school." },
                style = MaterialTheme.typography.labelSmall,
                color = extended.mutedText,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}



