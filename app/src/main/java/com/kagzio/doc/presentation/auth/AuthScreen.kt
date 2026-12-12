package com.kagzio.doc.presentation.auth

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusEvent
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.android.gms.auth.api.identity.GetPhoneNumberHintIntentRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.auth.api.phone.SmsRetriever
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Status
import com.kagzio.doc.R
import com.kagzio.doc.presentation.theme.PrimaryBlue

private val AuthGradient = Brush.linearGradient(
    colors = listOf(Color(0xFF3E0593), Color(0xFF0052CC)),
)

@Composable
fun AuthScreen(
    onAuthenticated: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AuthViewModel = hiltViewModel(),
) {
    val networkState by viewModel.state.collectAsStateWithLifecycle()
    var isSignUp by rememberSaveable { mutableStateOf(false) }
    var loginValue by rememberSaveable { mutableStateOf("") }
    var nameValue by rememberSaveable { mutableStateOf("") }
    var otp by remember { mutableStateOf("") }
    val sent by viewModel.sent.collectAsStateWithLifecycle()
    val cooldowns by viewModel.cooldowns.collectAsStateWithLifecycle()
    val otpKey = viewModel.otpKey(loginValue, isSignUp)
    val otpRequested = otpKey in sent
    val resendSeconds = cooldowns[otpKey] ?: 0
    LaunchedEffect(otpKey) { otp = "" }
    val scrollState = rememberScrollState()
    val context = LocalContext.current

    val otpConsentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val message = result.data?.getStringExtra(SmsRetriever.EXTRA_SMS_MESSAGE).orEmpty()
            Regex("\\b\\d{6}\\b").find(message)?.value?.let { code ->
                otp = code
            }
        }
    }
    val latestOtpConsentLauncher by rememberUpdatedState(otpConsentLauncher)
    val smsReceiver = remember {
        object : BroadcastReceiver() {
            override fun onReceive(receiverContext: Context, intent: Intent) {
                if (intent.action != SmsRetriever.SMS_RETRIEVED_ACTION) return
                val status = intent.getParcelableExtra<Status>(SmsRetriever.EXTRA_STATUS)
                if (status?.statusCode != CommonStatusCodes.SUCCESS) return
                val consentIntent =
                    intent.getParcelableExtra<Intent>(SmsRetriever.EXTRA_CONSENT_INTENT) ?: return
                latestOtpConsentLauncher.launch(consentIntent)
            }
        }
    }
    DisposableEffect(context, smsReceiver) {
        ContextCompat.registerReceiver(
            context,
            smsReceiver,
            IntentFilter(SmsRetriever.SMS_RETRIEVED_ACTION),
            SmsRetriever.SEND_PERMISSION,
            null,
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        onDispose { context.unregisterReceiver(smsReceiver) }
    }
    val phoneHintLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            runCatching { Identity.getSignInClient(context).getPhoneNumberFromIntent(result.data) }
                .getOrNull()
                ?.filter(Char::isDigit)
                ?.takeLast(10)
                ?.let { loginValue = it }
        }
    }
    val requestPhoneHint: () -> Unit = {
        Identity.getSignInClient(context)
            .getPhoneNumberHintIntent(GetPhoneNumberHintIntentRequest.builder().build())
            .addOnSuccessListener { pendingIntent ->
                phoneHintLauncher.launch(
                    IntentSenderRequest.Builder(pendingIntent.intentSender).build()
                )
            }
        Unit
    }
    LaunchedEffect(Unit) { requestPhoneHint() }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                AuthEvent.OtpSent -> otp = ""
                AuthEvent.Authenticated -> onAuthenticated()
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AuthGradient),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(scrollState),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 28.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        painterResource(R.drawable.ic_app_logo),
                        contentDescription = "App Logo",
                        tint = Color.White,
                        modifier = Modifier.size(48.dp)
                    )
                }
//                Icon(Icons.AutoMirrored.Filled.HelpOutline, "Help", tint = Color.White, modifier = Modifier.size(24.dp))
            }

            ImageHeader()
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = if (isSignUp) "Create Account" else "Welcome Back",
                color = Color.White,
                fontSize = 29.sp,
                lineHeight = 29.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = if (isSignUp) "Start your intelligent document journey" else "Log in to your intelligent archive",
                color = Color.White.copy(alpha = .85f),
                fontSize = 18.sp,
                lineHeight = 18.sp,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(20.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(Color.White)
                    .padding(horizontal = 24.dp, vertical = 24.dp),
            ) {
                AuthTabs(
                    isSignUp = isSignUp,
                    onSignIn = {
                        isSignUp = false
                        otp = ""
                        viewModel.clearError()
                    },
                    onSignUp = {
                        isSignUp = true
                        otp = ""
                        viewModel.clearError()
                    })
                Spacer(Modifier.height(10.dp))
                AuthField(
                    label = "Email Mobile Number",
                    value = loginValue,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Phone,
                        imeAction = if (isSignUp) ImeAction.Next else ImeAction.Done,
                    ),
                    onValueChange = { input ->
                        loginValue = input.filter { it.isDigit() }.take(10)
                    },
                    onPhoneHintClick = requestPhoneHint,
                )
                Spacer(Modifier.height(2.dp))
                if (isSignUp) {
                    AuthField(
                        label = "Enter Name",
                        value = nameValue,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Text,
                            capitalization = KeyboardCapitalization.Words,
                            imeAction = ImeAction.Done,
                        ),
                        onValueChange = { nameValue = it },
                    )
                    Spacer(Modifier.height(2.dp))
                }
                if (otpRequested) {
                    Text(
                        "Enter OTP",
                        color = PrimaryBlue,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(8.dp))
                    OtpFields(otp = otp, onOtpChanged = { otp = it })
                    Spacer(Modifier.height(30.dp))
                } else {
                    Spacer(Modifier.height(24.dp))
                }
                networkState.error?.let { message ->
                    Text(message, color = Color(0xFFB91C1C), fontSize = 13.sp, lineHeight = 13.sp)
                    Spacer(Modifier.height(12.dp))
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(43.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(PrimaryBlue)
                        .clickable {
                            if (networkState.isLoading || (!otpRequested && resendSeconds > 0)) return@clickable
                            if (otpRequested) {
                                viewModel.verifyOtp(
                                    loginValue,
                                    nameValue,
                                otp,
                                    isSignUp
                                )
                            } else {
                                SmsRetriever.getClient(context).startSmsUserConsent(null)
                                viewModel.requestOtp(loginValue, isSignUp)
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (networkState.isLoading) "Please wait…" else if (!otpRequested && resendSeconds > 0) "Send OTP in ${resendSeconds}s" else if (!otpRequested) "Send OTP" else if (isSignUp) "Create Account" else "Login",
                        color = Color.White,
                        fontSize = 14.sp
                    )
                }
                if (otpRequested) {
                    androidx.compose.material3.TextButton(
                        onClick = {
                            SmsRetriever.getClient(context).startSmsUserConsent(null)
                            viewModel.requestOtp(loginValue, isSignUp)
                        },
                        enabled = !networkState.isLoading && resendSeconds == 0,
                        modifier = Modifier.align(Alignment.End),
                        contentPadding = PaddingValues(0.dp),
                    ) {
                        Text(
                            if (resendSeconds > 0) "Resend OTP in ${resendSeconds}s" else "Resend OTP",
                            fontSize = 12.sp,
                            textDecoration = TextDecoration.Underline
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
            }
        }
    }
}

@Composable
private fun ImageHeader() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .wrapContentHeight(), contentAlignment = Alignment.Center
    ) {
        androidx.compose.foundation.Image(
            painter = painterResource(R.drawable.auth_scanner_illustration),
            contentDescription = "Scan a document",
            modifier = Modifier.size(256.dp),
        )
    }
}

@Composable
private fun AuthTabs(isSignUp: Boolean, onSignIn: () -> Unit, onSignUp: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(PrimaryBlue)
            .padding(6.dp)
    ) {
        AuthTab("Sign-In", !isSignUp, onSignIn)
        AuthTab("Sign-Up", isSignUp, onSignUp)
    }
}

@Composable
private fun RowScope.AuthTab(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .weight(1f)
            .clip(RoundedCornerShape(24.dp))
            .background(if (selected) Color.White else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 13.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            color = if (selected) PrimaryBlue else Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun AuthField(
    label: String,
    value: String,
    keyboardOptions: KeyboardOptions,
    onValueChange: (String) -> Unit,
    onPhoneHintClick: (() -> Unit)? = null,
) {
    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    var hasFocus by remember { mutableStateOf(false) }

    LaunchedEffect(hasFocus) {
        if (hasFocus) bringIntoViewRequester.bringIntoView()
    }

    Text(label, color = Color(0xFF1F2937), fontSize = 14.sp, fontWeight = FontWeight.Medium)
    Spacer(Modifier.height(8.dp))
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White)
            .border(
                width = if (hasFocus) 2.dp else 1.dp,
                color = if (hasFocus) PrimaryBlue else Color(0xFF6B7280),
                shape = RoundedCornerShape(12.dp),
            )
            .bringIntoViewRequester(bringIntoViewRequester),
        contentAlignment = Alignment.CenterStart,
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .onFocusEvent { hasFocus = it.hasFocus },
            singleLine = true,
            keyboardOptions = keyboardOptions,
            cursorBrush = SolidColor(PrimaryBlue),
            textStyle = androidx.compose.ui.text.TextStyle(
                color = Color.Black,
                fontSize = 15.sp,
                lineHeight = 15.sp,
            ),
            decorationBox = { innerTextField ->
                if (value.isEmpty()) {
                    Text(
                        text = if (label == "Enter Name") "Enter your name" else "Mobile number",
                        color = Color(0xFF6B7280),
                        fontSize = 14.sp,
                        lineHeight = 14.sp,
                    )
                }
                innerTextField()
            },
        )
    }
}

@Composable
private fun OtpFields(otp: String, onOtpChanged: (String) -> Unit) {
    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    val focusRequester = remember { FocusRequester() }
    var hasFocus by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }
    LaunchedEffect(hasFocus) {
        if (hasFocus) bringIntoViewRequester.bringIntoView()
    }

    Box(
        Modifier
            .fillMaxWidth()
            .bringIntoViewRequester(bringIntoViewRequester)
            .clickable { focusRequester.requestFocus() },
    ) {
        BasicTextField(
            value = otp,
            onValueChange = { input -> onOtpChanged(input.filter(Char::isDigit).take(6)) },
            modifier = Modifier
                .size(1.dp)
                .alpha(0f)
                .focusRequester(focusRequester)
                .onFocusEvent { hasFocus = it.hasFocus },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            repeat(6) { index ->
                val digit = otp.getOrNull(index)?.toString().orEmpty()
                val isActive = hasFocus && index == otp.length.coerceAtMost(5)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (digit.isEmpty() && !isActive) Color(0xFFE5E7EB) else Color.White)
                        .border(
                            width = if (digit.isNotEmpty() || isActive) 2.dp else 0.dp,
                            color = PrimaryBlue,
                            shape = RoundedCornerShape(9.dp),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = digit,
                        color = Color(0xFF111827),
                        fontSize = 20.sp,
                        lineHeight = 20.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}
