package com.kagzio.doc.presentation.about

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kagzio.doc.R
import com.kagzio.doc.presentation.common.BottomNavigationBar
import com.kagzio.doc.presentation.common.FloatingActionButtonItem
import com.kagzio.doc.presentation.theme.GradientBlueStart
import com.kagzio.doc.presentation.theme.GradientPurpleEnd
import com.kagzio.doc.presentation.theme.PrimaryBlue
import kotlinx.coroutines.flow.distinctUntilChanged

private fun tightStyle(
    fontSize: Int,
    fontWeight: FontWeight = FontWeight.Normal,
    color: Color = Color.Unspecified,
    textAlign: TextAlign = TextAlign.Unspecified,
    lineHeight: Int = fontSize,
): TextStyle = TextStyle(
    fontSize = fontSize.sp,
    lineHeight = lineHeight.sp,
    fontWeight = fontWeight,
    color = color,
    textAlign = textAlign,
)

private val BackgroundOffWhite = Color(0xFFF8FAFC)
private val TextDarkColor = Color(0xFF1E293B)

@Composable
fun ThirdPartyLicensesScreen(
    selectedNavIndex: Int,
    onNavItemSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    onStartScan: () -> Unit = {},
    onUpload: () -> Unit = {},
    onBack: () -> Unit = {},
) {
    val listState = rememberLazyListState()
    var controlsVisible by remember { mutableStateOf(true) }

    LaunchedEffect(listState) {
        snapshotFlow {
            listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
        }.distinctUntilChanged().collect { isAtTop ->
            controlsVisible = isAtTop
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            modifier = modifier,
            topBar = {
                ThirdPartyLicensesTopBar(onBack = onBack)
            },
            containerColor = BackgroundOffWhite,
        ) { innerPadding ->
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 120.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Last Updated Badge
                item {
                    LastUpdatedBadge(date = "April 2026")
                }

                // Intro Text
                item {
                    Text(
                        text = "Cogzio uses third-party libraries, tools, and services to deliver core features such as scanning, OCR, AI processing, storage, and analytics. We acknowledge and thank the creators of these technologies.",
                        style = tightStyle(14, FontWeight.Normal, TextDarkColor, lineHeight = 14),
                    )
                }

                // Gradient Licenses Card
                item {
                    LicensesGradientCard()
                }

                // Yellow Warning Card
                item {
                    LicenseWarningCard()
                }

                // Footer: Proudly Made in India
                item {
                    MadeInIndiaFooter()
                }
            }
        }

        // Floating Action Buttons
        AnimatedVisibility(
            visible = controlsVisible,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(
                    end = 16.dp,
                    bottom = 100.dp,
                ),
            enter = slideInHorizontally(
                initialOffsetX = { it },
            ) + fadeIn(),
            exit = slideOutHorizontally(
                targetOffsetX = { it },
            ) + fadeOut(),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                FloatingActionButtonItem(
                    iconRes = R.drawable.ic_upload,
                    onClick = onUpload,
                )

                FloatingActionButtonItem(
                    iconRes = R.drawable.ic_scan,
                    onClick = onStartScan,
                )
            }
        }

        // Floating bottom navigation
        AnimatedVisibility(
            visible = controlsVisible,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 36.dp),
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
        ) {
            BottomNavigationBar(
                selectedIndex = selectedNavIndex,
                onItemSelected = onNavItemSelected,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun ThirdPartyLicensesTopBar(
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
            text = "Third-Party Licenses",
            style = tightStyle(20, FontWeight.Bold, Color.White),
        )
    }
}

@Composable
private fun LastUpdatedBadge(
    date: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(
                Brush.horizontalGradient(
                    listOf(Color(0xFF3B0764), Color(0xFF1E3A8A)),
                ),
            )
            .padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        val annotatedText = buildAnnotatedString {
            withStyle(style = SpanStyle(fontWeight = FontWeight.Bold, color = Color.White)) {
                append("Last Updated: ")
            }
            withStyle(style = SpanStyle(fontWeight = FontWeight.Normal, color = Color.White.copy(alpha = 0.9f))) {
                append(date)
            }
        }
        Text(
            text = annotatedText,
            style = tightStyle(12, FontWeight.Normal, Color.White),
        )
    }
}

@Composable
private fun LicensesGradientCard(
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            GradientBlueStart,
                            GradientPurpleEnd,
                        ),
                    ),
                    shape = RoundedCornerShape(16.dp),
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 1. OCR & Image Processing
            LicenseCategorySection(
                title = "1.  OCR & Image Processing",
                libraryName = "Tesseract OCR",
                license = "Apache License 2.0",
                usedFor = "Text extraction from scanned documents",
            )

            DashedDivider()

            // 2. Cloud & Backend Services
            LicenseCategorySection(
                title = "2.  Cloud & Backend Services",
                libraryName = "Firebase (Authentication, Storage, Database)",
                license = "Google Terms of Service",
                usedFor = "User authentication, cloud storage, and backend services",
            )

            DashedDivider()

            // 3. AI & Processing
            LicenseCategorySection(
                title = "3.  AI & Processing",
                libraryName = "OpenAI API",
                license = "OpenAI Terms of Use",
                usedFor = "AI-based document understanding, tagging, and summarization",
            )

            DashedDivider()

            // 4. Search Engine
            LicenseCategorySection(
                title = "4.  Search Engine",
                libraryName = "Meilisearch / Elasticsearch",
                license = "MIT / Elastic License",
                usedFor = "Fast document search and indexing",
            )
        }
    }
}

@Composable
private fun LicenseCategorySection(
    title: String,
    libraryName: String,
    license: String,
    usedFor: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = tightStyle(16, FontWeight.Bold, Color.White),
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "• $libraryName",
            style = tightStyle(14, FontWeight.Bold, Color.White),
            modifier = Modifier.padding(start = 4.dp),
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = "  License: $license",
            style = tightStyle(12, FontWeight.Normal, Color.White.copy(alpha = 0.85f)),
            modifier = Modifier.padding(start = 12.dp),
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = "  Used for: $usedFor",
            style = tightStyle(12, FontWeight.Normal, Color.White.copy(alpha = 0.85f), lineHeight = 12),
            modifier = Modifier.padding(start = 12.dp),
        )
    }
}

@Composable
private fun DashedDivider(
    color: Color = Color.White.copy(alpha = 0.35f),
    modifier: Modifier = Modifier,
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp),
    ) {
        drawLine(
            color = color,
            start = Offset(0f, 0f),
            end = Offset(size.width, 0f),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f),
            strokeWidth = 1.dp.toPx(),
        )
    }
}

@Composable
private fun LicenseWarningCard(
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFFEFCE8)),
        border = BorderStroke(1.5.dp, Color(0xFFEAB308)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_warning),
                contentDescription = "Warning",
                modifier = Modifier.size(44.dp),
            )

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "All third-party libraries remain the property of their respective owners. We do not claim ownership over third-party technologies. Usage complies with respective license terms",
                style = tightStyle(13, FontWeight.Medium, Color(0xFFA16207), textAlign = TextAlign.Center, lineHeight = 13),
            )
        }
    }
}

@Composable
private fun MadeInIndiaFooter(
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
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
