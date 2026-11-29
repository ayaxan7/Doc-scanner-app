package com.kagzio.doc.presentation.profile

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kagzio.doc.R
import com.kagzio.doc.presentation.common.BottomNavigationBar
import com.kagzio.doc.presentation.common.FloatingActionButtonItem
import com.kagzio.doc.presentation.theme.PrimaryBlue
import kotlinx.coroutines.flow.distinctUntilChanged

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

private val BackgroundOffWhite = Color(0xFFF8FAFC)
private val TextDarkColor = Color(0xFF1E293B)
private val TextMutedColor = Color(0xFF64748B)
private val CardBorderColor = Color(0xFFE2E8F0)
private val DividerColor = Color(0xFFF1F5F9)

@Composable
fun ProfileScreen(
    selectedNavIndex: Int,
    onNavItemSelected: (Int) -> Unit,
    onStartScan: () -> Unit = {},
    onUpload: () -> Unit = {},
    onBack: () -> Unit = {},
    onEditProfile: () -> Unit = {},
    onMyDocuments: () -> Unit = {},
    onAboutApp: () -> Unit = {},
    onSettings: () -> Unit = {},
    onTrash: () -> Unit = {},
    onSubscription: () -> Unit = {},
    onHelpSupport: () -> Unit = {},
    onShareApp: () -> Unit = {},
    onSignOut: () -> Unit = {},
    profileViewModel: ProfileViewModel = hiltViewModel(),
) {
    val uiState by profileViewModel.uiState.collectAsStateWithLifecycle()

    ProfileContent(
        uiState = uiState,
        selectedNavIndex = selectedNavIndex,
        onNavItemSelected = onNavItemSelected,
        onStartScan = onStartScan,
        onUpload = onUpload,
        onBack = onBack,
        onEditProfile = onEditProfile,
        onMyDocuments = onMyDocuments,
        onAboutApp = onAboutApp,
        onSettings = onSettings,
        onTrash = onTrash,
        onSubscription = onSubscription,
        onHelpSupport = onHelpSupport,
        onShareApp = onShareApp,
        onSignOut = onSignOut,
    )
}

@Composable
fun ProfileContent(
    uiState: ProfileUiState,
    selectedNavIndex: Int,
    onNavItemSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    onStartScan: () -> Unit = {},
    onUpload: () -> Unit = {},
    onBack: () -> Unit = {},
    onEditProfile: () -> Unit = {},
    onMyDocuments: () -> Unit = {},
    onAboutApp: () -> Unit = {},
    onSettings: () -> Unit = {},
    onTrash: () -> Unit = {},
    onSubscription: () -> Unit = {},
    onHelpSupport: () -> Unit = {},
    onShareApp: () -> Unit = {},
    onSignOut: () -> Unit = {},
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
                ProfileTopBar(onBack = onBack)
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
                // 1. Avatar & User Info
                item {
                    UserProfileSection(
                        userName = uiState.userName,
                        userEmail = uiState.userEmail,
                        isPremium = uiState.isPremium,
                        onEditClick = onEditProfile,
                    )
                }

                // 2. "My Document" Gradient Card
                item {
                    MyDocumentCard(
                        documentCount = uiState.documentCount,
                        onClick = onMyDocuments,
                    )
                }

                // 3. Settings / Options Menu Card
                item {
                    ProfileMenuCard(
                        onAboutApp = onAboutApp,
                        onSettings = onSettings,
                        onTrash = onTrash,
                        onSubscription = onSubscription,
                        onHelpSupport = onHelpSupport,
                        onShareApp = onShareApp,
                        onSignOut = onSignOut,
                    )
                }

                // 4. "Invite & Share" Gradient Card
                item {
                    InviteAndShareCard(
                        onShareNow = onShareApp,
                    )
                }

                // 5. Footer: Made in India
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
private fun ProfileTopBar(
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
            text = "Profile",
            style = tightStyle(20, FontWeight.Bold, Color.White),
        )
    }
}

@Composable
private fun UserProfileSection(
    userName: String,
    userEmail: String,
    isPremium: Boolean,
    onEditClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Avatar with edit badge
        Box(
            modifier = Modifier.size(92.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(92.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFD9D9D9)),
            )

            // Edit icon button
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .align(Alignment.BottomEnd)
                    .clip(CircleShape)
                    .background(PrimaryBlue)
                    .border(2.dp, Color.White, CircleShape)
                    .clickable(onClick = onEditClick),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_profile_edit),
                    contentDescription = "Edit Profile",
                    tint = Color.White,
                    modifier = Modifier.size(15.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Name
        Text(
            text = userName,
            style = tightStyle(19, FontWeight.Bold, TextDarkColor),
        )

        Spacer(modifier = Modifier.height(4.dp))

        // Email
        Text(
            text = userEmail,
            style = tightStyle(13, FontWeight.Normal, TextMutedColor),
        )

        if (isPremium) {
            Spacer(modifier = Modifier.height(10.dp))

            // Premium Member badge
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color(0xFF0F399B), Color(0xFF4A1078)),
                        ),
                    )
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_profile_badge),
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(13.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Premium Member",
                    style = tightStyle(11, FontWeight.Medium, Color.White),
                )
            }
        }
    }
}

@Composable
private fun MyDocumentCard(
    documentCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val countText = if (documentCount > 0) "$documentCount Scan items" else "220 Scan items"

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color(0xFF3B0764),
                            Color(0xFF1E3A8A),
                            Color(0xFF0284C7),
                        ),
                    ),
                    shape = RoundedCornerShape(16.dp),
                )
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.White),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_profile_document),
                        contentDescription = null,
                        tint = PrimaryBlue,
                        modifier = Modifier.size(24.dp),
                    )
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column {
                    Text(
                        text = "My Document",
                        style = tightStyle(16, FontWeight.Bold, Color.White),
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = countText,
                        style = tightStyle(12, FontWeight.Normal, Color.White.copy(alpha = 0.85f)),
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileMenuCard(
    onAboutApp: () -> Unit,
    onSettings: () -> Unit,
    onTrash: () -> Unit,
    onSubscription: () -> Unit,
    onHelpSupport: () -> Unit,
    onShareApp: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = androidx.compose.foundation.BorderStroke(1.dp, CardBorderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            ProfileMenuItem(
                iconRes = R.drawable.ic_profile_about,
                title = "About App",
                onClick = onAboutApp,
            )
            HorizontalDivider(color = DividerColor, thickness = 1.dp, modifier = Modifier.padding(horizontal = 16.dp))

            ProfileMenuItem(
                iconRes = R.drawable.ic_profile_settings,
                title = "Settings",
                onClick = onSettings,
            )
            HorizontalDivider(color = DividerColor, thickness = 1.dp, modifier = Modifier.padding(horizontal = 16.dp))

            ProfileMenuItem(
                iconRes = R.drawable.ic_profile_trash,
                title = "Trash",
                onClick = onTrash,
            )
            HorizontalDivider(color = DividerColor, thickness = 1.dp, modifier = Modifier.padding(horizontal = 16.dp))

            ProfileMenuItem(
                iconRes = R.drawable.ic_profile_subscription,
                title = "Subscription",
                onClick = onSubscription,
            )
            HorizontalDivider(color = DividerColor, thickness = 1.dp, modifier = Modifier.padding(horizontal = 16.dp))

            ProfileMenuItem(
                iconRes = R.drawable.ic_profile_help,
                title = "Help & Support",
                onClick = onHelpSupport,
            )
            HorizontalDivider(color = DividerColor, thickness = 1.dp, modifier = Modifier.padding(horizontal = 16.dp))

            ProfileMenuItem(
                iconRes = R.drawable.ic_profile_share,
                title = "Share App",
                onClick = onShareApp,
            )
            HorizontalDivider(color = DividerColor, thickness = 1.dp, modifier = Modifier.padding(horizontal = 16.dp))

            ProfileMenuItem(
                iconRes = R.drawable.ic_profile_logout,
                title = "Sign Out",
                onClick = onSignOut,
            )
        }
    }
}

@Composable
private fun ProfileMenuItem(
    iconRes: Int,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 15.dp),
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
            style = tightStyle(15, FontWeight.SemiBold, TextDarkColor),
        )
    }
}

@Composable
private fun InviteAndShareCard(
    onShareNow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color(0xFF3B0764),
                            Color(0xFF1E40AF),
                            Color(0xFF0284C7),
                        ),
                    ),
                    shape = RoundedCornerShape(16.dp),
                )
                .padding(16.dp),
        ) {
            // Watermark decoration in background
            Icon(
                painter = painterResource(id = R.drawable.ic_profile_share_now),
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.15f),
                modifier = Modifier
                    .size(90.dp)
                    .align(Alignment.BottomEnd),
            )

            Column(
                modifier = Modifier.fillMaxWidth(0.85f),
            ) {
                Text(
                    text = "Invite & Share",
                    style = tightStyle(16, FontWeight.Bold, Color.White),
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Share it with your friends and simplify their document life",
                    style = tightStyle(12, FontWeight.Normal, Color.White.copy(alpha = 0.85f)),
                )
                Spacer(modifier = Modifier.height(12.dp))

                // "Share Now" pill button
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0xFF0F399B).copy(alpha = 0.7f))
                        .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                        .clickable(onClick = onShareNow)
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_profile_share_now),
                        contentDescription = "Share Now",
                        tint = Color.White,
                        modifier = Modifier.size(11.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Share Now",
                        style = tightStyle(11, FontWeight.SemiBold, Color.White),
                    )
                }
            }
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
            painter = painterResource(id = R.drawable.ic_profile_heart),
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
