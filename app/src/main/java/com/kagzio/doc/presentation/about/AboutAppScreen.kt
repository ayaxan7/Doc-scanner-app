package com.kagzio.doc.presentation.about

import android.content.Context
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kagzio.doc.BuildConfig
import com.kagzio.doc.R
import com.kagzio.doc.presentation.common.BottomNavigationBar
import com.kagzio.doc.presentation.common.FloatingActionButtonItem
import com.kagzio.doc.presentation.common.components.InviteAndShareCard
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
private val TextMutedColor = Color(0xFF64748B)
private val DividerColor = Color(0xFFF1F5F9)

@Composable
fun AboutAppScreen(
    selectedNavIndex: Int,
    onNavItemSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    onStartScan: () -> Unit = {},
    onUpload: () -> Unit = {},
    onBack: () -> Unit = {},
    onRateApp: () -> Unit = {},
    onTermsConditions: () -> Unit = {},
    onThirdPartyLicenses: () -> Unit = {},
    onPrivacyPolicy: () -> Unit = {},
    onShareNow: () -> Unit = {},
    appVersion: String = BuildConfig.VERSION_NAME,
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
                AboutAppTopBar(onBack = onBack)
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
                // Version Header
                item {
                    Text(
                        text = "Version $appVersion",
                        style = tightStyle(18, FontWeight.Bold, TextDarkColor),
                        modifier = Modifier.padding(vertical = 4.dp),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider(color = DividerColor, thickness = 1.dp)
                }

                // Menu items (Rate the App, Terms and conditions, Third-Party Licenses, Privacy Policy)
                item {
                    AboutAppMenuSection(
                        onRateApp = onRateApp,
                        onTermsConditions = onTermsConditions,
                        onThirdPartyLicenses = onThirdPartyLicenses,
                        onPrivacyPolicy = onPrivacyPolicy,
                    )
                }

                // Copyright Card
                item {
                    CopyrightCard()
                }

                // "Invite & Share" Gradient Card
                item {
                    InviteAndShareCard(onShareNow = onShareNow)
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
private fun AboutAppTopBar(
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
            text = "About App",
            style = tightStyle(20, FontWeight.Bold, Color.White),
        )
    }
}

@Composable
private fun AboutAppMenuSection(
    onRateApp: () -> Unit,
    onTermsConditions: () -> Unit,
    onThirdPartyLicenses: () -> Unit,
    onPrivacyPolicy: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    // Resolve icon resource or fallback until user places their XML assets in res/drawable/
    val rateAppIcon = remember(context) { getDrawableId(context, "ic_rate_the_app_icon", R.drawable.ic_heart) }
    val termsIcon = remember(context) { getDrawableId(context, "ic_terms_conditions_icon", R.drawable.ic_profile_document) }
    val licensesIcon = remember(context) { getDrawableId(context, "ic_third_party_licenses_icon", R.drawable.ic_profile_settings) }
    val privacyIcon = remember(context) { getDrawableId(context, "ic_privacy_policy_icon", R.drawable.ic_profile_about) }

    Column(modifier = modifier.fillMaxWidth()) {
        // Rate the App
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onRateApp)
                .padding(vertical = 14.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                painter = painterResource(id = rateAppIcon),
                contentDescription = "Rate the App",
                tint = TextDarkColor,
                modifier = Modifier
                    .size(22.dp)
                    .padding(top = 2.dp),
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column {
                Text(
                    text = "Rate the App",
                    style = tightStyle(16, FontWeight.Bold, TextDarkColor),
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "If you enjoy using Kagzio, please rate us and share your feedback. It helps us improve!",
                    style = tightStyle(13, FontWeight.Normal, TextMutedColor, lineHeight = 13),
                )
            }
        }
        HorizontalDivider(color = DividerColor, thickness = 1.dp)

        // Terms and conditions
        AboutMenuItemSimple(
            iconRes = termsIcon,
            title = "Terms and conditions",
            onClick = onTermsConditions,
        )
        HorizontalDivider(color = DividerColor, thickness = 1.dp)

        // Third-Party Licenses
        AboutMenuItemSimple(
            iconRes = licensesIcon,
            title = "Third-Party Licenses",
            onClick = onThirdPartyLicenses,
        )
        HorizontalDivider(color = DividerColor, thickness = 1.dp)

        // Privacy Policy
        AboutMenuItemSimple(
            iconRes = privacyIcon,
            title = "Privacy Policy",
            onClick = onPrivacyPolicy,
        )
        HorizontalDivider(color = DividerColor, thickness = 1.dp)
    }
}

@Composable
private fun AboutMenuItemSimple(
    iconRes: Int,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(id = iconRes),
            contentDescription = title,
            tint = TextDarkColor,
            modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = title,
            style = tightStyle(16, FontWeight.Bold, TextDarkColor),
        )
    }
}

@Composable
private fun CopyrightCard(
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.5.dp, PrimaryBlue),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "© 2026 Kagzio. All rights reserved.",
                style = tightStyle(15, FontWeight.Bold, PrimaryBlue, textAlign = TextAlign.Center),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Kagzio and its logo are trademarks of C.H.I.R.A.G. Technologies. All other trademarks belong to their respective owners.",
                style = tightStyle(12, FontWeight.Normal, PrimaryBlue, textAlign = TextAlign.Center, lineHeight = 12),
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
            contentDescription = null,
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

@DrawableRes
private fun getDrawableId(context: Context, resName: String, @DrawableRes fallback: Int): Int {
    val id = context.resources.getIdentifier(resName, "drawable", context.packageName)
    return if (id != 0) id else fallback
}
