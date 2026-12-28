package com.kagzio.doc.presentation.home

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kagzio.doc.R
import com.kagzio.doc.presentation.common.BottomNavigationBar
import com.kagzio.doc.presentation.common.FloatingActionButtonItem
import com.kagzio.doc.presentation.common.components.AiSmartTagsBanner
import com.kagzio.doc.presentation.common.components.DocumentCard
import com.kagzio.doc.presentation.common.components.SectionHeader
import com.kagzio.doc.presentation.home.components.OpenFileBanner
import com.kagzio.doc.presentation.home.model.ToolItem
import com.kagzio.doc.presentation.theme.PrimaryBlue
import com.kagzio.doc.presentation.theme.SecondaryColor
import com.kagzio.doc.presentation.theme.TextDark
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    onStartScan: () -> Unit,
    onUpload: () -> Unit,
    onSplitFile: () -> Unit = {},
    onMergePdf: () -> Unit = {},
    onCompressDoc: () -> Unit = {},
    onConvertFiles: () -> Unit = {},
    onOcr: () -> Unit = {},
    onAiTools: () -> Unit = {},
    onDocsClick: () -> Unit = {},
    selectedNavIndex: Int = 0,
    onNavItemSelected: (Int) -> Unit = {},
    onDocumentClick: (Long) -> Unit = {},
    homeViewModel: HomeViewModel = hiltViewModel(),
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    val uiState by homeViewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    HomeContent(
        uiState = uiState,
        onStartScan = onStartScan,
        onUpload = onUpload,
        onSplitFile = onSplitFile,
        onMergePdf = onMergePdf,
        onCompressDoc = onCompressDoc,
        onConvertFiles = onConvertFiles,
        onOcr = onOcr,
        onAiTools = onAiTools,
        onDocsClick = onDocsClick,
        selectedNavIndex = selectedNavIndex,
        onNavItemSelected = onNavItemSelected,
        onDocumentClick = onDocumentClick,
        onDocumentFavourite = { docId, isFav ->
            homeViewModel.toggleFavourite(docId, isFav)
        },
        onDocumentDelete = { docId ->
            homeViewModel.deleteDocument(docId)
        },
        onDocumentShare = { docId ->
            homeViewModel.shareDocument(docId) { exported ->
                coroutineScope.launch {
                    val mime = if (exported.fileName.endsWith(
                            ".csv", ignoreCase = true
                        )
                    ) "text/csv" else "application/pdf"
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = mime
                        putExtra(Intent.EXTRA_STREAM, exported.uri.toUri())
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(shareIntent, exported.fileName))
                }
            }
        },
        snackbarHostState = snackbarHostState,
    )
}

@Composable
fun HomeContent(
    uiState: HomeUiState,
    onStartScan: () -> Unit,
    onUpload: () -> Unit = {},
    onSplitFile: () -> Unit = {},
    onMergePdf: () -> Unit = {},
    onCompressDoc: () -> Unit = {},
    onConvertFiles: () -> Unit = {},
    onOcr: () -> Unit = {},
    onAiTools: () -> Unit = {},
    onDocsClick: () -> Unit = {},
    selectedNavIndex: Int,
    onNavItemSelected: (Int) -> Unit,
    onDocumentClick: (Long) -> Unit = {},
    onDocumentFavourite: (Long, Boolean) -> Unit = { _, _ -> },
    onDocumentDelete: (Long) -> Unit = {},
    onDocumentShare: (Long) -> Unit = {},
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    val tools = HomeDefaults.tools
    val favoriteDocs = HomeDefaults.favoriteDocuments

    val recentDocs = if (uiState.showFavourites) {
        uiState.documents.filterNot { it.isFavourite }
    } else {
        uiState.documents
    }

    var expandedMenuKey by remember { mutableStateOf<Pair<String, Long>?>(null) }
    val listState = rememberLazyListState()

    var controlsVisible by remember { mutableStateOf(true) }

    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }.collect { scrolling ->
            if (scrolling) {
                controlsVisible = true
            } else {
                delay(2_000)
                controlsVisible = false
            }
        }
    }
    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            modifier = modifier, topBar = {
                HeaderSection(onScanNowClick = onStartScan, onDocsClick = onDocsClick)
            }, containerColor = Color.White
        ) { innerPadding ->
            SnackbarHost(hostState = snackbarHostState)
            LazyColumn(
                state = listState, modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),

                contentPadding = PaddingValues(
                    top = 10.dp, bottom = 20.dp
                )
            ) {
                // Tools Section
                item {
                    ToolsSection(tools = tools, onToolClick = { tool ->
                        when (tool.title) {
                            "Scan" -> onStartScan()
                            "Upload file" -> onUpload()
                            "Split" -> onSplitFile()
                            "Merge" -> onMergePdf()
                            "Compress" -> onCompressDoc()
                            "Convert" -> onConvertFiles()
                            "Extract Text" -> onOcr()
                            "AI" -> onAiTools()
                        }
                    })
                }

                // Secondary Banner
                item {
                    Spacer(modifier = Modifier.height(10.dp))
                    OpenFileBanner(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                horizontal = 16.dp
                            ), onUploadClick = onUpload
                    )
                }

                if (recentDocs.isNotEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(12.dp))

                        SectionHeader(
                            title = "Recent Documents", onActionClick = {})
                    }

                    items(recentDocs.take(4)) { doc ->
                        val docId = doc.id.toLongOrNull() ?: 0L
                        val menuKey = "recent" to docId
                        Spacer(modifier = Modifier.height(4.dp))
                        DocumentCard(
                            document = doc,
                            onClick = { onDocumentClick(docId) },
                            onMenuClick = {
                                expandedMenuKey = menuKey
                            },
                            menuExpanded = expandedMenuKey == menuKey,
                            onMenuDismiss = {
                                expandedMenuKey = null
                            },
                            onFavourite = {
                                expandedMenuKey = null
                                onDocumentFavourite(docId, !doc.isFavourite)
                            },
                            onShare = {
                                expandedMenuKey = null
                                onDocumentShare(docId)
                            },
                            onDelete = {
                                expandedMenuKey = null
                                onDocumentDelete(docId)
                            })

                    }
                    // Recent Documents (show only the last 4)
//                    items(uiState.documents.take(4)) { doc ->
//                        val docId = doc.id.toLongOrNull() ?: 0L
//                        val expanded = expandedMenuDocId == docId
//
//                        Box(
//                            modifier = Modifier
//                                .fillMaxWidth()
//                                .padding(horizontal = 16.dp, vertical = 6.dp)
//                        ) {
//                            DocumentCard(
//                                document = doc,
//                                onClick = { onDocumentClick(docId) },
//                                onMenuClick = {
//                                    expandedMenuDocId = docId
//                                })
//                            DropdownMenu(
//                                expanded = expanded, onDismissRequest = {
//                                    expandedMenuDocId = null
//                                }) {
//                                DropdownMenuItem(text = { Text("Share") }, onClick = {
//                                    expandedMenuDocId = null
//                                    onDocumentShare(docId)
//                                })
//
//                                DropdownMenuItem(text = { Text("Delete") }, onClick = {
//                                    expandedMenuDocId = null
//                                    onDocumentDelete(docId)
//                                })
//                            }
//                        }
//                    }
                }

                // Favourite Documents
                if (uiState.favouriteDocuments.isNotEmpty() && uiState.showFavourites) {
                    item {
                        Spacer(modifier = Modifier.height(16.dp))

                        SectionHeader(
                            title = "Favourite Documents",
                            actionText = null,
                            onActionClick = null,
                        )
                    }

                    items(uiState.favouriteDocuments) { doc ->
                        val docId = doc.id.toLongOrNull() ?: 0L
                        val menuKey = "fav" to docId
                        Spacer(modifier = Modifier.height(4.dp))
                        DocumentCard(
                            document = doc,
                            onClick = { onDocumentClick(docId) },
                            onMenuClick = {
                                expandedMenuKey = menuKey
                            },
                            menuExpanded = expandedMenuKey == menuKey,
                            onMenuDismiss = {
                                expandedMenuKey = null
                            },
                            onFavourite = {
                                expandedMenuKey = null
                                onDocumentFavourite(docId, !doc.isFavourite)
                            },
                            onShare = {
                                expandedMenuKey = null
                                onDocumentShare(docId)
                            },
                            onDelete = {
                                expandedMenuKey = null
                                onDocumentDelete(docId)
                            },
                        )
                    }
                }
                item {
                    Spacer(modifier = Modifier.height(56.dp))
                }
            }
        }
// Floating Action Buttons
        AnimatedVisibility(
            visible = controlsVisible,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(
                    end = 16.dp, bottom = 100.dp
                ),
            enter = slideInHorizontally(
                initialOffsetX = { it }) + fadeIn(),
            exit = slideOutHorizontally(
                targetOffsetX = { it }) + fadeOut()) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                FloatingActionButtonItem(
                    iconRes = R.drawable.ic_upload, onClick = onUpload
                )

                FloatingActionButtonItem(
                    iconRes = R.drawable.ic_scan, onClick = onStartScan
                )
            }
        }
        // Floating bottom navigation
        AnimatedVisibility(
            visible = true,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 36.dp),
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),

            ) {
            BottomNavigationBar(
                selectedIndex = selectedNavIndex,
                onItemSelected = onNavItemSelected,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun HeaderSection(
    onScanNowClick: () -> Unit,
    onDocsClick: () -> Unit = {},
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(175.dp)
                .background(
                    color = PrimaryBlue, shape = RoundedCornerShape(
                        bottomStart = 24.dp, bottomEnd = 24.dp
                    )
                )
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = 16.dp, end = 16.dp, top = 12.dp
                )
        ) {
            // Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {

                Column {
                    Box(
                        modifier = Modifier
                            .size(130.dp, 48.dp)
                            .background(
                                shape = RoundedCornerShape(24.dp), color = Color.Unspecified
                            )
                    ) {
                        Image(
                            painter = painterResource(R.drawable.ic_app_logo),
                            contentDescription = "Logo",
                            alignment = Alignment.CenterStart,
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    shape = RoundedCornerShape(24.dp), color = Color.Unspecified
                                )
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 0.dp),
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_heart),
                            contentDescription = "Made in India",
                            tint = Color.White.copy(alpha = 0.92f),
                            modifier = Modifier.size(12.dp),
                        )
                        Text(
                            text = "Proudly Made in India",
                            color = Color.White.copy(alpha = 0.92f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_profile_help),
                        contentDescription = "Docs & Help",
                        tint = Color.White,
                        modifier = Modifier
                            .size(24.dp)
                            .clickable(onClick = onDocsClick),
                    )
                    Image(
                        painter = painterResource(
                            id = R.drawable.ic_notifications
                        ), contentDescription = "Notifications", modifier = Modifier.size(24.dp)
                    )
                }
            }

            // AI Banner
            AiSmartTagsBanner(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                onScanNowClick = onScanNowClick
            )
        }
    }
}

@Composable
fun ToolsSection(tools: List<ToolItem>, onToolClick: (ToolItem) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val primaryTools = remember(tools) {
        tools.filterNot { it.title == "Convert" || it.title == "Extract Text" || it.title == "AI" }.take(5)
    }
    val extraTools = remember(tools) {
        val convertItem = tools.firstOrNull { it.title == "Convert" } ?: ToolItem(
            "Convert",
            R.drawable.ic_convert_files
        )
        val ocrItem =
            tools.firstOrNull { it.title == "Extract Text" } ?: ToolItem("Extract Text", R.drawable.ic_add_text)
        val aiItem = tools.firstOrNull { it.title == "AI" } ?: ToolItem("AI", R.drawable.ic_ai_chat)
        listOf(convertItem, ocrItem, aiItem)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {

        Text(
            text = "Tools", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = TextDark
        )

        val row1 = primaryTools.take(3)
        val row2 = primaryTools.drop(3)

        if (row1.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                for (item in row1) {
                    Box(modifier = Modifier.weight(1f)) {
                        ToolCard(item = item, onClick = { onToolClick(item) })
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            for (item in row2) {
                Box(modifier = Modifier.weight(1f)) {
                    ToolCard(item = item, onClick = { onToolClick(item) })
                }
            }
            Box(modifier = Modifier.weight(1f)) {
                MoreLessToolCard(
                    expanded = expanded,
                    onClick = { expanded = !expanded },
                )
            }
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                for (item in extraTools) {
                    Box(modifier = Modifier.weight(1f)) {
                        ToolCard(item = item, onClick = { onToolClick(item) })
                    }
                }
            }
        }
    }
}

@Composable
private fun MoreLessToolCard(
    expanded: Boolean,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = SecondaryColor
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    vertical = 14.dp, horizontal = 4.dp
                ), horizontalAlignment = Alignment.CenterHorizontally
        ) {

            Icon(
                imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                contentDescription = if (expanded) "Less" else "More tools",
                tint = PrimaryBlue,
                modifier = Modifier.size(24.dp),
            )


            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = if (expanded) "Less" else "More tools",
                fontSize = 13.sp,
                lineHeight = 13.sp,
                fontWeight = FontWeight.Medium,
                color = PrimaryBlue,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun ToolCard(item: ToolItem, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = SecondaryColor
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    vertical = 14.dp, horizontal = 4.dp
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                painter = painterResource(
                    id = item.iconRes
                ),
                contentDescription = item.title,
                tint = PrimaryBlue,
                modifier = Modifier.size(24.dp)
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = item.title,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = PrimaryBlue,
                maxLines = 1,
                lineHeight = 12.sp
            )
        }
    }
}
