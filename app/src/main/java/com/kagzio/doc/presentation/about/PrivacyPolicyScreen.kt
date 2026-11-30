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
fun PrivacyPolicyScreen(
    onBack: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            PrivacyPolicyTopBar(onBack = onBack)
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
                                listOf(Color(0xFF4A1078), Color(0xFF0F4C97)),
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
                    text = "Welcome to Cogzio. Your privacy is important to us. This policy explains how we collect, use, and protect your information.",
                    style = TextStyle(
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        color = Color(0xFF1E293B),
                    ),
                )
            }

            // Main gradient policy card
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color(0xFF4A1078),
                                    Color(0xFF1E3A8A),
                                    Color(0xFF0F4C97),
                                ),
                            ),
                        )
                        .padding(20.dp),
                ) {
                    PolicySectionTitle("1. Information We Collect")
                    Spacer(modifier = Modifier.height(8.dp))
                    PolicySubTitle("Account Information")
                    PolicyBullet("Name")
                    PolicyBullet("Email address or phone number")
                    Spacer(modifier = Modifier.height(6.dp))
                    PolicySubTitle("Documents You Scan")
                    PolicyBullet("Images and documents you scan using the app")
                    PolicyBullet("Extracted text (OCR)")
                    Spacer(modifier = Modifier.height(6.dp))
                    PolicySubTitle("Usage Data")
                    PolicyBullet("App usage (features used, interactions)")
                    PolicyBullet("Device information (basic technical data)")

                    DashedPolicyDivider()

                    PolicySectionTitle("2. How We Use Your Information")
                    Spacer(modifier = Modifier.height(8.dp))
                    PolicySubTitle("We use your data to:")
                    PolicyBullet("Provide scanning and AI features")
                    PolicyBullet("Organize and store your documents")
                    PolicyBullet("Improve app performance and experience")
                    PolicyBullet("Provide support and respond to queries")

                    DashedPolicyDivider()

                    PolicySectionTitle("3. Document Privacy")
                    Spacer(modifier = Modifier.height(8.dp))
                    PolicyBullet("Your documents are processed only to provide app features")
                    PolicyBullet("We do not sell your personal data or documents")
                    PolicyBullet("Your data is handled securely")

                    DashedPolicyDivider()

                    PolicySectionTitle("4. Account & Storage")
                    Spacer(modifier = Modifier.height(8.dp))
                    PolicyBullet("If you create an account, your documents may be stored securely in the cloud")
                    PolicyBullet("Without login, your data may not be saved permanently")

                    DashedPolicyDivider()

                    PolicySectionTitle("5. Data Security")
                    Spacer(modifier = Modifier.height(8.dp))
                    PolicySubTitle("We take reasonable steps to protect your data, including:")
                    PolicyBullet("Secure storage systems")
                    PolicyBullet("Access control and encryption (where applicable)")
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "However, no system is 100% secure.",
                        style = TextStyle(
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            color = Color.White.copy(alpha = 0.9f),
                        ),
                    )

                    DashedPolicyDivider()

                    PolicySectionTitle("6. Sharing of Information")
                    Spacer(modifier = Modifier.height(8.dp))
                    PolicySubTitle("We do not sell your data.")
                    PolicySubTitle("We may share limited information only with trusted services to:")
                    PolicyBullet("Provide app functionality (e.g., cloud storage, AI processing)")
                    PolicyBullet("Improve performance")

                    DashedPolicyDivider()

                    PolicySectionTitle("7. Your Control")
                    Spacer(modifier = Modifier.height(8.dp))
                    PolicyBullet("Edit or delete your documents anytime")
                    PolicyBullet("Delete your account")
                    PolicyBullet("Contact us for data-related requests")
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
                        text = "We collect basic account and document data to provide scanning and AI features.\nYour data is not sold and is handled securely.",
                        style = TextStyle(
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            fontWeight = FontWeight.Medium,
                            color = PrimaryBlue,
                            textAlign = TextAlign.Center,
                        ),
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
private fun PrivacyPolicyTopBar(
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
            text = "Privacy Policy",
            style = tightStyle(20, FontWeight.Bold, Color.White),
        )
    }
}

@Composable
private fun PolicySectionTitle(text: String) {
    Text(
        text = text,
        style = tightStyle(16, FontWeight.Bold, Color.White),
    )
}

@Composable
private fun PolicySubTitle(text: String) {
    Text(
        text = text,
        style = TextStyle(
            fontSize = 13.sp,
            lineHeight = 18.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
        ),
    )
}

@Composable
private fun PolicyBullet(text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 6.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = "•",
            style = TextStyle(
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = Color.White.copy(alpha = 0.9f),
            ),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = text,
            style = TextStyle(
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = Color.White.copy(alpha = 0.9f),
            ),
        )
    }
}

@Composable
private fun DashedPolicyDivider() {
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
