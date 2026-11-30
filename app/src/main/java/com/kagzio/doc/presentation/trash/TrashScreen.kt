package com.kagzio.doc.presentation.trash

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.kagzio.doc.R
import com.kagzio.doc.presentation.common.BottomNavigationBar
import com.kagzio.doc.presentation.common.FloatingActionButtonItem
import com.kagzio.doc.presentation.theme.PrimaryBlue
import com.kagzio.doc.presentation.theme.TagBlueBg
import kotlinx.coroutines.flow.distinctUntilChanged
import java.io.File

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
private val CardBorderColor = Color(0xFFE2E8F0)
private val DialogButtonGradient = Brush.horizontalGradient(
    listOf(Color(0xFF4A0E4E), Color(0xFF0D3B99)),
)

@Composable
fun TrashScreen(
    selectedNavIndex: Int,
    onNavItemSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    onStartScan: () -> Unit = {},
    onUpload: () -> Unit = {},
    onBack: () -> Unit = {},
    trashViewModel: TrashViewModel = hiltViewModel(),
) {
    val uiState by trashViewModel.uiState.collectAsStateWithLifecycle()

    TrashContent(
        uiState = uiState,
        selectedNavIndex = selectedNavIndex,
        onNavItemSelected = onNavItemSelected,
        onStartScan = onStartScan,
        onUpload = onUpload,
        onBack = onBack,
        onRestoreClick = trashViewModel::onRestoreClicked,
        onDeletePermanentlyClick = trashViewModel::onDeletePermanentlyClicked,
        modifier = modifier,
    )

    // Restore confirmation dialog
    uiState.documentToRestore?.let { doc ->
        TrashActionDialog(
            iconRes = R.drawable.restore_dialog_icon,
            title = "Restore Document?",
            message = "“${doc.title}” will be restored to its original folder.",
            confirmButtonText = "Yes , Restore",
            onDismiss = trashViewModel::dismissRestoreDialog,
            onConfirm = trashViewModel::confirmRestore,
        )
    }

    // Permanent delete confirmation dialog
    uiState.documentToDeletePermanently?.let { doc ->
        TrashActionDialog(
            iconRes = R.drawable.delete_dialog_icon,
            title = "Delete Permanently?",
            message = "“${doc.title}” will be permanently deleted and cannot be recovered.",
            confirmButtonText = "Yes , Delete",
            onDismiss = trashViewModel::dismissDeletePermanentlyDialog,
            onConfirm = trashViewModel::confirmDeletePermanently,
        )
    }
}

@Composable
fun TrashContent(
    uiState: TrashUiState,
    selectedNavIndex: Int,
    onNavItemSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    onStartScan: () -> Unit = {},
    onUpload: () -> Unit = {},
    onBack: () -> Unit = {},
    onRestoreClick: (TrashItemUiModel) -> Unit = {},
    onDeletePermanentlyClick: (TrashItemUiModel) -> Unit = {},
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
                TrashTopBar(onBack = onBack)
            },
            containerColor = BackgroundOffWhite,
        ) { innerPadding ->
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 120.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (uiState.documents.isEmpty() && !uiState.isLoading) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "Trash is empty",
                                style = tightStyle(15, FontWeight.Medium, TextMutedColor),
                            )
                        }
                    }
                }

                items(uiState.documents, key = { it.id }) { item ->
                    TrashDocumentCard(
                        item = item,
                        onRestore = { onRestoreClick(item) },
                        onDelete = { onDeletePermanentlyClick(item) },
                    )
                }

                item {
                    Spacer(modifier = Modifier.height(16.dp))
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
private fun TrashTopBar(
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
            text = "Trash",
            style = tightStyle(20, FontWeight.Bold, Color.White),
        )
    }
}

@Composable
private fun TrashDocumentCard(
    item: TrashItemUiModel,
    onRestore: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, CardBorderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.5.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Thumbnail image
            Box(
                modifier = Modifier
                    .size(width = 72.dp, height = 56.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF1F2937)),
                contentAlignment = Alignment.Center,
            ) {
                if (!item.thumbnailPath.isNullOrBlank()) {
                    AsyncImage(
                        model = File(item.thumbnailPath),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_profile_document),
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.6f),
                        modifier = Modifier.size(24.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Document info
            Column(
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = item.title,
                    style = tightStyle(15, FontWeight.Bold, TextDarkColor),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = item.subtitle,
                    style = tightStyle(12, FontWeight.Normal, TextMutedColor),
                    maxLines = 1,
                )
                if (!item.tag.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(TagBlueBg)
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = item.tag,
                            style = tightStyle(11, FontWeight.Medium, PrimaryBlue),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Restore action
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clickable(onClick = onRestore)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_restore_file),
                    contentDescription = "Restore",
                    tint = TextMutedColor,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "Restore",
                    style = tightStyle(10, FontWeight.Normal, TextMutedColor),
                )
            }

            // Delete action
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clickable(onClick = onDelete)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_profile_trash),
                    contentDescription = "Delete",
                    tint = TextMutedColor,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "Delete",
                    style = tightStyle(10, FontWeight.Normal, TextMutedColor),
                )
            }
        }
    }
}

@Composable
private fun TrashActionDialog(
    iconRes: Int,
    title: String,
    message: String,
    confirmButtonText: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Image(
                    painter = painterResource(id = iconRes),
                    contentDescription = null,
                    modifier = Modifier.size(80.dp),
                )

                Spacer(modifier = Modifier.height(18.dp))

                Text(
                    text = title,
                    style = tightStyle(20, FontWeight.Bold, TextDarkColor, textAlign = TextAlign.Center),
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = message,
                    style = tightStyle(13, FontWeight.Normal, TextDarkColor, textAlign = TextAlign.Center, lineHeight = 19),
                )

                Spacer(modifier = Modifier.height(24.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // "No , Cancel"
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(CircleShape)
                            .border(1.dp, PrimaryBlue, CircleShape)
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "No , Cancel",
                            style = tightStyle(13, FontWeight.SemiBold, PrimaryBlue),
                        )
                    }

                    // Confirm button ("Yes , Restore" or "Yes , Delete")
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(CircleShape)
                            .background(DialogButtonGradient)
                            .clickable(onClick = onConfirm),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = confirmButtonText,
                            style = tightStyle(13, FontWeight.SemiBold, Color.White),
                        )
                    }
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
