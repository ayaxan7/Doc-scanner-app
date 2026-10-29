package com.chirag.scanapp.presentation.folders

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chirag.scanapp.presentation.common.BottomNavigationBar
import com.chirag.scanapp.presentation.common.components.DocumentCard
import com.chirag.scanapp.presentation.common.components.SubScreenHeader
import com.chirag.scanapp.presentation.theme.TextGray

@Composable
fun FolderDetailScreen(
    selectedNavIndex: Int,
    onNavItemSelected: (Int) -> Unit,
    onBack: () -> Unit,
    folderDetailViewModel: FolderDetailViewModel = hiltViewModel(),
) {
    val uiState by folderDetailViewModel.uiState.collectAsStateWithLifecycle()

    FolderDetailContent(
        uiState = uiState,
        onBack = onBack,
        selectedNavIndex = selectedNavIndex,
        onNavItemSelected = onNavItemSelected,
    )
}

@Composable
fun FolderDetailContent(
    uiState: FolderDetailUiState,
    onBack: () -> Unit,
    selectedNavIndex: Int,
    onNavItemSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            SubScreenHeader(
                title = uiState.title,
                subtitle = "${uiState.documents.size} " +
                    if (uiState.documents.size == 1) "document" else "documents",
                onBack = onBack,
            )
        },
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

            uiState.documents.isEmpty() -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "This folder is empty",
                    color = TextGray,
                    fontSize = 15.sp,
                )
            }

            else -> LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(uiState.documents, key = { it.id }) { document ->
                    DocumentCard(document = document)
                }
            }
        }
    }
}
