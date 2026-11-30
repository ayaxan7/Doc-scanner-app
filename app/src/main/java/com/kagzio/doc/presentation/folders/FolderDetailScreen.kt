
package com.kagzio.doc.presentation.folders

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kagzio.doc.R
import com.kagzio.doc.core.util.formatRelativeTime
import com.kagzio.doc.presentation.common.components.DocumentCard
import com.kagzio.doc.presentation.theme.PrimaryBlue
import com.kagzio.doc.presentation.theme.TextGray

@Composable
fun FolderDetailScreen(
    onBack: () -> Unit,
    selectedNavIndex: Int = 2,
    onNavItemSelected: (Int) -> Unit = {},
    onDocumentClick: (Long) -> Unit = {},
    onDocumentShare: (Long) -> Unit = {},
    folderDetailViewModel: FolderDetailViewModel = hiltViewModel(),
) {
    val uiState by folderDetailViewModel.uiState.collectAsStateWithLifecycle()

    FolderDetailContent(
        uiState = uiState,
        onBack = onBack,
        selectedNavIndex = selectedNavIndex,
        onNavItemSelected = onNavItemSelected,
        onDocumentClick = { docId, title, fromSearch ->
            if (fromSearch) {
                folderDetailViewModel.recordSearchOpen(docId, title)
            }
            onDocumentClick(docId)
        },
        onSortSelected = folderDetailViewModel::onSortOptionSelected,
        onDocumentFavourite = { docId, isFav ->
            folderDetailViewModel.toggleFavourite(docId, isFav)
        },
        onDocumentShare = onDocumentShare,
        onDocumentDelete = {
            folderDetailViewModel.deleteDocument(it)
        },
        onDeleteFolder = {
            folderDetailViewModel.deleteFolder(onSuccess = onBack)
        },
    )
}

@Composable
fun FolderDetailContent(
    uiState: FolderDetailUiState,
    onBack: () -> Unit,
    selectedNavIndex: Int = 2,
    onNavItemSelected: (Int) -> Unit = {},
    onDocumentClick: (Long, String, Boolean) -> Unit = { _, _, _ -> },
    onSortSelected: (FolderSortOption) -> Unit = {},
    onDocumentFavourite: (Long, Boolean) -> Unit = { _, _ -> },
    onDocumentShare: (Long) -> Unit = {},
    onDocumentDelete: (Long) -> Unit = {},
    onDeleteFolder: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var searchQuery by remember {
        mutableStateOf("")
    }

    var expandedMenuDocId by remember {
        mutableStateOf<Long?>(null)
    }

    var sortMenuExpanded by remember {
        mutableStateOf(false)
    }

    var showDeleteFolderDialog by remember {
        mutableStateOf(false)
    }

    val filteredDocs = remember(uiState.documents, searchQuery) {
        if (searchQuery.isBlank()) {
            uiState.documents
        } else {
            uiState.documents.filter {
                it.title.contains(searchQuery.trim(), ignoreCase = true)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.White),
    ) {
        // ── Top Bar ──────────────────────────────────────────────
        FolderDetailTopBar(
            title = uiState.title,
            subtitle = formatRelativeTime(uiState.lastUpdatedAt).ifEmpty {
                null
            },
            onBack = onBack,
            onDeleteFolder = { showDeleteFolderDialog = true },
        )

        Spacer(modifier = Modifier.height(14.dp))

        // ── Search Bar ──────────────────────────────────────────
        FolderDetailSearchBar(
            query = searchQuery,
            onQueryChange = {
                searchQuery = it
            },
            modifier = Modifier.padding(horizontal = 16.dp),
        )

        Spacer(modifier = Modifier.height(14.dp))

        // ── Sort Button + File Count Row ────────────────────────
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.Start,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Sort Button
            Box {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(PrimaryBlue)
                        .clickable {
                            sortMenuExpanded = true
                        }
                        .padding(
                            horizontal = 7.dp,
                            vertical = 4.dp,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        painter = painterResource(
                            id = R.drawable.ic_sort
                        ),
                        contentDescription = "Sort",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp),
                    )

                    Text(
                        text = "Sort",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                // Sort Dropdown
                DropdownMenu(
                    expanded = sortMenuExpanded,
                    onDismissRequest = {
                        sortMenuExpanded = false
                    },
                    modifier = Modifier.background(Color.White),
                ) {
                    FolderSortOption.entries.forEach { option ->
                        val isSelected = uiState.sortOption == option

                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = option.displayName,
                                    fontSize = 14.sp,
                                    fontWeight = if (isSelected) {
                                        FontWeight.Bold
                                    } else {
                                        FontWeight.Normal
                                    },
                                    color = if (isSelected) {
                                        PrimaryBlue
                                    } else {
                                        Color(0xFF1E293B)
                                    },
                                )
                            },
                            onClick = {
                                onSortSelected(option)
                                sortMenuExpanded = false
                            },
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            // File Count Tag
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50.dp))
                    .border(
                        width = 1.dp,
                        color = PrimaryBlue.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(50.dp),
                    )
                    .background(
                        PrimaryBlue.copy(alpha = 0.08f)
                    )
                    .padding(
                        horizontal = 8.dp,
                        vertical = 0.dp,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "${filteredDocs.size} ${
                        if (filteredDocs.size == 1) {
                            "File"
                        } else {
                            "Files"
                        }
                    }",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = PrimaryBlue,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // ── Content ─────────────────────────────────────────────
        when {
            uiState.error != null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = uiState.error.literalOrNull().orEmpty(),
                        color = TextGray,
                        fontSize = 15.sp,
                    )
                }
            }

            uiState.documents.isEmpty() && !uiState.isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "This folder is empty",
                        color = TextGray,
                        fontSize = 15.sp,
                    )
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        bottom = 24.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(
                        filteredDocs,
                        key = { it.id },
                    ) { document ->
                        val docId =
                            document.id.toLongOrNull() ?: 0L

                        DocumentCard(
                            document = document,
                            onClick = {
                                onDocumentClick(
                                    docId,
                                    document.title,
                                    searchQuery.isNotBlank(),
                                )
                            },
                            onMenuClick = {
                                expandedMenuDocId = docId
                            },
                            menuExpanded = expandedMenuDocId == docId,
                            onMenuDismiss = {
                                expandedMenuDocId = null
                            },
                            onFavourite = {
                                expandedMenuDocId = null
                                onDocumentFavourite(docId, !document.isFavourite)
                            },
                            onShare = {
                                expandedMenuDocId = null
                                onDocumentShare(docId)
                            },
                            onDelete = {
                                expandedMenuDocId = null
                                onDocumentDelete(docId)
                            },
                        )
                    }
                }
            }
        }

        if (showDeleteFolderDialog) {
            val docCount = uiState.documents.size
            AlertDialog(
                onDismissRequest = { showDeleteFolderDialog = false },
                title = {
                    Text(
                        text = "Delete \"${uiState.title}\"?",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1E293B),
                    )
                },
                text = {
                    Text(
                        text = if (docCount == 0) {
                            "This folder is empty and will be permanently deleted."
                        } else {
                            "The folder will be deleted. Its $docCount document${if (docCount == 1) "" else "s"} will not be deleted — they'll just no longer belong to any folder."
                        },
                        fontSize = 14.sp,
                        color = Color(0xFF475569),
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showDeleteFolderDialog = false
                            onDeleteFolder()
                        },
                    ) {
                        Text("Delete", color = Color(0xFFDC2626), fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteFolderDialog = false }) {
                        Text("Cancel", color = Color(0xFF64748B))
                    }
                },
            )
        }
    }
}

@Composable
private fun FolderDetailTopBar(
    title: String,
    subtitle: String?,
    onBack: () -> Unit,
    onDeleteFolder: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(PrimaryBlue)
            .statusBarsPadding()
            .padding(
                horizontal = 14.dp,
                vertical = 14.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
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

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            if (subtitle != null) {
                Text(
                    text = subtitle,
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                )
            }
        }

        if (onDeleteFolder != null) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onDeleteFolder),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Delete Folder",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }
        } else {
            Spacer(modifier = Modifier.size(36.dp))
        }
    }
}

@Composable
private fun FolderDetailSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(50.dp))
            .background(Color(0xFFF8FAFC))
            .border(
                1.dp,
                Color(0xFFE2E8F0),
                RoundedCornerShape(50.dp),
            )
            .padding(
                horizontal = 16.dp,
                vertical = 12.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Default.Search,
            contentDescription = "Search",
            tint = PrimaryBlue,
            modifier = Modifier.size(20.dp),
        )

        Spacer(modifier = Modifier.width(10.dp))

        Box(
            modifier = Modifier.weight(1f)
        ) {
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
                    .clickable {
                        onQueryChange("")
                    },
            )
        }
    }
}
