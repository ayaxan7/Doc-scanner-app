package com.chirag.scanapp.presentation.folders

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chirag.scanapp.domain.model.Folder
import com.chirag.scanapp.presentation.common.BottomNavigationBar
import com.chirag.scanapp.presentation.common.components.SubScreenHeader
import com.chirag.scanapp.presentation.theme.PrimaryBlue
import com.chirag.scanapp.presentation.theme.TagBlueBg
import com.chirag.scanapp.presentation.theme.TextDark
import com.chirag.scanapp.presentation.theme.TextGray

@Composable
fun FoldersScreen(
    selectedNavIndex: Int,
    onNavItemSelected: (Int) -> Unit,
    onFolderClick: (String) -> Unit,
    foldersViewModel: FoldersViewModel = hiltViewModel(),
) {
    val uiState by foldersViewModel.uiState.collectAsStateWithLifecycle()

    FoldersContent(
        uiState = uiState,
        onFolderClick = onFolderClick,
        selectedNavIndex = selectedNavIndex,
        onNavItemSelected = onNavItemSelected,
    )
}

@Composable
fun FoldersContent(
    uiState: FoldersUiState,
    onFolderClick: (String) -> Unit,
    selectedNavIndex: Int,
    onNavItemSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = { SubScreenHeader(title = "Folders") },
        bottomBar = {
            BottomNavigationBar(
                selectedIndex = selectedNavIndex,
                onItemSelected = onNavItemSelected,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            )
        },
        containerColor = Color.White,
    ) { innerPadding ->
        when {
            uiState.error != null -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = uiState.error.literalOrNull().orEmpty(),
                    color = TextGray,
                    fontSize = 15.sp,
                )
            }

            uiState.folders.isEmpty() -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "No folders yet. Scan a document to create one.",
                    color = TextGray,
                    fontSize = 15.sp,
                )
            }

            else -> LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(uiState.folders, key = { it.id }) { folder ->
                    FolderRow(folder = folder, onClick = { onFolderClick(folder.id) })
                }
            }
        }
    }
}

@Composable
private fun FolderRow(folder: Folder, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.5.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(TagBlueBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.Folder,
                    contentDescription = null,
                    tint = PrimaryBlue,
                    modifier = Modifier.size(24.dp),
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = folder.label,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextDark,
                )
                Spacer(modifier = Modifier.size(3.dp))
                Text(
                    text = "${folder.documentCount} " +
                        if (folder.documentCount == 1) "document" else "documents",
                    fontSize = 12.sp,
                    color = TextGray,
                )
            }

            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = TextGray,
            )
        }
    }
}
