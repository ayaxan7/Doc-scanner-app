package com.kagzio.doc.presentation.about

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kagzio.doc.R
import com.kagzio.doc.presentation.theme.GradientBlueStart
import com.kagzio.doc.presentation.theme.GradientPurpleEnd
import com.kagzio.doc.presentation.theme.PrimaryBlue

private fun tightStyle(
    fontSize: Int,
    fontWeight: FontWeight = FontWeight.Normal,
    color: Color = Color.Unspecified,
    textAlign: TextAlign = TextAlign.Unspecified,
): TextStyle = TextStyle(
    fontSize = fontSize.sp,
    lineHeight = fontSize.sp,
    fontWeight = fontWeight,
    color = color,
    textAlign = textAlign,
)

@Composable
fun TermsAndConditionsScreen(
    onBack: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TermsTopBar(onBack = onBack)
        },
        containerColor = Color.White,
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Last Updated pill
            item {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(
                                listOf(GradientPurpleEnd, GradientBlueStart),
                            ),
                        )
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = "Last Updated: April 2026",
                        style = tightStyle(12, FontWeight.SemiBold, Color.White),
                    )
                }
            }

            // Intro text
            item {
                Text(
                    text = "Welcome to Kagzio. By using our app, you agree to the following terms. Please read them carefully.",
                    style = tightStyle(14, FontWeight.Normal, Color(0xFF1E293B)),
                )
            }

            // Main gradient terms card
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(GradientBlueStart, GradientPurpleEnd),
                            ),
                        )
                        .padding(20.dp),
                ) {
                    TermsSectionTitle("1. Acceptance of Terms")
                    Spacer(modifier = Modifier.height(8.dp))
                    TermsBody("By accessing or using Kagzio, you agree to be bound by these Terms & Conditions.")
                    Spacer(modifier = Modifier.height(4.dp))
                    TermsBody("If you do not agree, please do not use the app.")

                    DashedTermsDivider()

                    TermsSectionTitle("2. Description of Service")
                    Spacer(modifier = Modifier.height(8.dp))
                    TermsSubTitle("Kagzio provides:")
                    TermsBullet("Document scanning")
                    TermsBullet("OCR (text extraction)")
                    TermsBullet("AI-based document organization")
                    TermsBullet("Cloud storage (if enabled)")
                    Spacer(modifier = Modifier.height(4.dp))
                    TermsBody("We may update or improve features at any time.")

                    DashedTermsDivider()

                    TermsSectionTitle("3. User Account")
                    Spacer(modifier = Modifier.height(8.dp))
                    TermsBullet("You may use limited features without logging in.")
                    TermsBullet("To access full features, you must create an account.")
                    TermsBullet("You are responsible for maintaining the confidentiality of your account.")
                    TermsBullet("You must provide accurate information.")

                    DashedTermsDivider()

                    TermsSectionTitle("4. Free Trial & Usage Limits")
                    Spacer(modifier = Modifier.height(8.dp))
                    TermsBullet("Users may receive a limited number of free scans without login.")
                    TermsBullet("After the trial ends, login or signup is required.")
                    TermsBullet("We reserve the right to modify free limits at any time.")

                    DashedTermsDivider()

                    TermsSectionTitle("5. User Responsibilities")
                    Spacer(modifier = Modifier.height(8.dp))
                    TermsSubTitle("You agree NOT to:")
                    TermsBullet("Upload illegal, harmful, or copyrighted content without permission")
                    TermsBullet("Use the app for fraudulent or abusive activities")
                    TermsBullet("Attempt to hack, reverse engineer, or disrupt the service")
                    Spacer(modifier = Modifier.height(4.dp))
                    TermsBody("You are responsible for the content you scan and upload.")

                    DashedTermsDivider()

                    TermsSectionTitle("6. Data & Privacy")
                    Spacer(modifier = Modifier.height(8.dp))
                    TermsBullet("Your documents are processed to provide scanning and AI features")
                    TermsBullet("We do not sell your personal data")
                    TermsBullet("Data handling is governed by our Privacy Policy")

                    DashedTermsDivider()

                    TermsSectionTitle("7. Cloud Storage & Backup")
                    Spacer(modifier = Modifier.height(8.dp))
                    TermsBullet("Logged-in users may have cloud storage access")
                    TermsBullet("We strive to keep your data safe, but we do not guarantee against data loss")
                    TermsBullet("Users are advised to keep backups of important documents")

                    DashedTermsDivider()

                    TermsSectionTitle("8. Subscription & Payments")
                    Spacer(modifier = Modifier.height(8.dp))
                    TermsBullet("Some features may require a paid plan")
                    TermsBullet("Payments are handled through app stores or payment providers")
                    TermsBullet("Subscriptions renew automatically unless cancelled")

                    DashedTermsDivider()

                    TermsSectionTitle("9. Intellectual Property")
                    Spacer(modifier = Modifier.height(8.dp))
                    TermsBullet("The app, design, and technology belong to Kagzio")
                    TermsBullet("Users retain ownership of their uploaded documents")
                    TermsBullet("You grant us permission to process your content to provide services")
                }
            }

            // Outlined summary card
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.dp, PrimaryBlue, RoundedCornerShape(14.dp))
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "By using this app, you agree to our Terms & Conditions. You are responsible for your content, and some features may require login or subscription.",
                        style = tightStyle(13, FontWeight.Medium, PrimaryBlue, TextAlign.Center),
                    )
                }
            }

            // Footer
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_heart),
                        contentDescription = "Made in India",
                        tint = PrimaryBlue,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Proudly Made in India",
                        style = tightStyle(13, FontWeight.SemiBold, PrimaryBlue),
                    )
                }
            }
        }
    }
}

@Composable
private fun TermsTopBar(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(PrimaryBlue)
            .statusBarsPadding()
            .height(56.dp)
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.align(Alignment.CenterStart),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                tint = Color.White,
            )
        }
        Text(
            text = "Terms and conditions",
            style = tightStyle(20, FontWeight.Bold, Color.White),
        )
    }
}

@Composable
private fun TermsSectionTitle(text: String) {
    Text(
        text = text,
        style = tightStyle(16, FontWeight.Bold, Color.White),
    )
}

@Composable
private fun TermsSubTitle(text: String) {
    Text(
        text = text,
        style = tightStyle(13, FontWeight.SemiBold, Color.White),
    )
}

@Composable
private fun TermsBody(text: String) {
    Text(
        text = text,
        style = tightStyle(13, FontWeight.Normal, Color.White.copy(alpha = 0.9f)),
    )
}

@Composable
private fun TermsBullet(text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 6.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = "•",
            style = tightStyle(13, FontWeight.Normal, Color.White.copy(alpha = 0.9f)),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = text,
            style = tightStyle(13, FontWeight.Normal, Color.White.copy(alpha = 0.9f)),
        )
    }
}

@Composable
private fun DashedTermsDivider() {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 14.dp)
            .height(1.dp),
    ) {
        drawLine(
            color = Color.White.copy(alpha = 0.35f),
            start = Offset(0f, 0f),
            end = Offset(size.width, 0f),
            strokeWidth = 2f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f),
        )
    }
}
