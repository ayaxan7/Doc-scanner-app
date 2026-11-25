package com.kagzio.doc.presentation.folders

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ElevatedButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import com.kagzio.doc.R
import com.kagzio.doc.presentation.common.BottomNavigationBar
import com.kagzio.doc.presentation.common.FloatingActionButtonItem
import com.kagzio.doc.core.util.formatRelativeTime
import com.kagzio.doc.presentation.folders.components.CreateFolderButton
import com.kagzio.doc.presentation.folders.components.FolderGridCard
import com.kagzio.doc.presentation.folders.model.FolderItemUiModel
import com.kagzio.doc.presentation.theme.PrimaryBlue

@Composable
fun FoldersScreen(
    selectedNavIndex: Int,
    onNavItemSelected: (Int) -> Unit,
    onFolderClick: (String) -> Unit,
    onBack: () -> Unit = {},
    onStartScan: () -> Unit = {},
    onUpload: () -> Unit = {},
    foldersViewModel: FoldersViewModel = hiltViewModel(),
) {
    val uiState by foldersViewModel.uiState.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    FoldersContent(
        uiState = uiState,
        onFolderClick = onFolderClick,
        onBack = onBack,
        onStartScan = onStartScan,
        onUpload = onUpload,
        selectedNavIndex = selectedNavIndex,
        onNavItemSelected = onNavItemSelected,
        onCreateFolder = { name, color ->
            scope.launch {
                foldersViewModel.createFolder(name, color)
            }
        },
    )
}

@Composable
fun FoldersContent(
    uiState: FoldersUiState,
    onFolderClick: (String) -> Unit,
    selectedNavIndex: Int,
    onNavItemSelected: (Int) -> Unit,
    onBack: (() -> Unit)? = null,
    onStartScan: () -> Unit = {},
    onUpload: () -> Unit = {},
    onCreateFolder: (String, Long) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
) {
    var searchQuery by remember { mutableStateOf("") }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()
    var controlsVisible by remember { mutableStateOf(true) }

    LaunchedEffect(scrollState) {
        snapshotFlow {
            scrollState.value == 0
        }.distinctUntilChanged().collect { isAtTop ->
            controlsVisible = isAtTop
        }
    }

    val displayFolders = remember(uiState.folders, searchQuery) {
        val baseList = uiState.folders.map { folder ->
            FolderItemUiModel(
                id = folder.id,
                title = folder.label,
                description = folder.description,
                fileCountText = "${folder.documentCount} Files",
                updatedText = formatRelativeTime(folder.lastUpdatedAt),
                accentColor = Color(folder.color),
                iconRes = R.drawable.ic_notes_folder,
            )
        }

        if (searchQuery.isBlank()) {
            baseList
        } else {
            baseList.filter { it.title.contains(searchQuery.trim(), ignoreCase = true) }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.White),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.White),
        ) {
            // ── Top Bar ──────────────────────────────────────────────
            FoldersTopBar(
                title = "Folders",
                onBack = onBack,
                onAddFolder = { showCreateFolderDialog = true },
            )

            // ── Scrollable Body ──────────────────────────────────────
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState),
            ) {
                Spacer(modifier = Modifier.height(14.dp))

                // Search Bar
                FoldersSearchBar(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    modifier = Modifier.padding(horizontal = 16.dp),
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Error message if any
                if (uiState.error != null) {
                    Text(
                        text = uiState.error.literalOrNull().orEmpty(),
                        color = Color(0xFFDC2626),
                        fontSize = 14.sp,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                    )
                }

                // Empty state: no folders yet
                if (uiState.folders.isEmpty() && uiState.isLoading == false) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 40.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_notes_folder),
                            contentDescription = "No folders",
                            modifier = Modifier.size(64.dp),
                            colorFilter = ColorFilter.tint(Color(0xFFCBD5E1)),
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "No folders yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color(0xFF475569),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Scan or upload a document and it will be sorted into a folder automatically, or create your first folder below.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFF64748B),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.width(260.dp),
                        )
                        Spacer(modifier = Modifier.height(24.dp))
                        ElevatedButton(
                            onClick = { showCreateFolderDialog = true },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Create Folder")
                        }
                    }
                } else {
                    // 2-Column Folders Grid
                    displayFolders.chunked(2).forEach { rowItems ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            rowItems.forEach { folderItem ->
                                FolderGridCard(
                                    item = folderItem,
                                    onClick = { onFolderClick(folderItem.id) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            // If single item in the row, add spacer for symmetric grid alignment
                            if (rowItems.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // "+ Create Folder" dashed pill button
                    CreateFolderButton(
                        onClick = { showCreateFolderDialog = true },
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }

                // Extra clearance so content scrolls clear of FABs and BottomBar
                Spacer(modifier = Modifier.height(160.dp))
            }
        }

        // ── Floating Action Buttons (Upload & Scan) ──────────────────
        AnimatedVisibility(
            visible = controlsVisible,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 100.dp),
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

        // ── Bottom Navigation Bar ────────────────────────────────────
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

        // ── Create Folder Dialog ─────────────────────────────────────
        if (showCreateFolderDialog) {
            var newFolderName by remember { mutableStateOf("") }
            var selectedColorIndex by remember { mutableIntStateOf(0) }
            val colorOptions = listOf(
                Color(0xFF1E40AF), // Blue
                Color(0xFFDC2626), // Red
                Color(0xFF16A34A), // Green
                Color(0xFF9333EA), // Purple
            )

            AlertDialog(
                onDismissRequest = { showCreateFolderDialog = false },
                title = {
                    Text(
                        text = "Create Folder",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1E293B),
                    )
                },
                text = {
                    Column {
                        OutlinedTextField(
                            value = newFolderName,
                            onValueChange = { newFolderName = it },
                            placeholder = { Text("Folder name") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = PrimaryBlue,
                                focusedLabelColor = PrimaryBlue,
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = "Color Accent",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF64748B),
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            colorOptions.forEachIndexed { index, color ->
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                        .border(
                                            width = if (selectedColorIndex == index) 2.5.dp else 0.dp,
                                            color = if (selectedColorIndex == index) Color(0xFF1E293B) else Color.Transparent,
                                            shape = CircleShape,
                                        )
                                        .clickable { selectedColorIndex = index },
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            if (newFolderName.isNotBlank()) {
                                onCreateFolder(newFolderName.trim(), colorOptions[selectedColorIndex].value.toLong())
                                showCreateFolderDialog = false
                            }
                        },
                    ) {
                        Text("Create", color = PrimaryBlue, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showCreateFolderDialog = false }) {
                        Text("Cancel", color = Color(0xFF64748B))
                    }
                },
            )
        }
    }
}

@Composable
private fun FoldersTopBar(
    title: String,
    onBack: (() -> Unit)?,
    onAddFolder: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(PrimaryBlue)
            .statusBarsPadding()
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }
        } else {
            Spacer(modifier = Modifier.size(36.dp))
        }

        Text(
            text = title,
            color = Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f),
        )

        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(Color.White)
                .clickable(onClick = onAddFolder),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = "Add Folder",
                tint = PrimaryBlue,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun FoldersSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(50.dp))
            .background(Color(0xFFF8FAFC))
            .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(50.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Default.Search,
            contentDescription = "Search",
            tint = PrimaryBlue,
            modifier = Modifier.size(20.dp),
        )

        Spacer(modifier = Modifier.width(10.dp))

        Box(modifier = Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(
                    text = "Search",
                    color = Color(0xFF64748B),
                    fontSize = 15.sp,
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                textStyle = TextStyle(
                    color = Color(0xFF1E293B),
                    fontSize = 15.sp,
                ),
                cursorBrush = SolidColor(PrimaryBlue),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (query.isNotEmpty()) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Clear search",
                tint = Color(0xFF94A3B8),
                modifier = Modifier
                    .size(18.dp)
                    .clickable { onQueryChange("") },
            )
        }
    }
}
