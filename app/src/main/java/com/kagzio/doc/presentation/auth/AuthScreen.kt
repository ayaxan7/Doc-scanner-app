package com.kagzio.doc.presentation.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusEvent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import com.kagzio.doc.R
import com.kagzio.doc.presentation.theme.PrimaryBlue

private val AuthGradient = Brush.linearGradient(
    colors = listOf(Color(0xFF3E0593), Color(0xFF0052CC)),
)

@Composable
fun AuthScreen(
    onMockLogin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var isSignUp by remember { mutableStateOf(false) }
    var loginValue by remember { mutableStateOf("") }
    var nameValue by remember { mutableStateOf("") }
    var otp by remember { mutableStateOf(List(6) { "" }) }
    var otpRequested by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()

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
Spacer(modifier= Modifier.height(12.dp))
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
                        otpRequested = false
                        otp = List(6) { "" }
                    },
                    onSignUp = {
                        isSignUp = true
                        otpRequested = false
                        otp = List(6) { "" }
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
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(43.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(PrimaryBlue)
                        .clickable {
                            if (otpRequested) onMockLogin() else otpRequested = true
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (!otpRequested) "Send OTP" else if (isSignUp) "Create Account" else "Login",
                        color = Color.White,
                        fontSize = 14.sp
                    )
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
private fun OtpFields(otp: List<String>, onOtpChanged: (List<String>) -> Unit) {
    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    var hasFocus by remember { mutableStateOf(false) }

    LaunchedEffect(hasFocus) {
        if (hasFocus) bringIntoViewRequester.bringIntoView()
    }

    Row(
        Modifier
            .fillMaxWidth()
            .bringIntoViewRequester(bringIntoViewRequester)
            .onFocusEvent { hasFocus = it.hasFocus },
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        otp.forEachIndexed { index, value ->
            val isFilled = value.isNotEmpty()
            OutlinedTextField(
                value = value,
                onValueChange = { input ->
                    onOtpChanged(
                        otp.toMutableList().also { it[index] = input.take(1) })
                },
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp),
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = if (index == otp.lastIndex) ImeAction.Done else ImeAction.Next,
                ),
                textStyle = androidx.compose.ui.text.TextStyle(
                    textAlign = TextAlign.Center,
                    fontSize = 12.sp
                ),
                shape = RoundedCornerShape(9.dp),
                enabled = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = if (isFilled) Color.White else Color(0xFFE5E7EB),
                    unfocusedContainerColor = if (isFilled) Color.White else Color(0xFFE5E7EB),
                    focusedBorderColor = if (isFilled) PrimaryBlue else Color.Transparent,
                    unfocusedBorderColor = if (isFilled) PrimaryBlue else Color.Transparent,
                ),
            )
        }
    }
}
