package com.chirag.scanapp.presentation.navigation

import android.content.Context
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.navigation.navigation
import com.chirag.scanapp.presentation.document.DocumentScreen
import com.chirag.scanapp.presentation.folders.FolderDetailScreen
import com.chirag.scanapp.presentation.folders.FoldersScreen
import com.chirag.scanapp.presentation.home.HomeScreen
import com.chirag.scanapp.presentation.profile.ProfileScreen
import com.chirag.scanapp.presentation.scanner.PendingScanPagesHolder
import com.chirag.scanapp.presentation.scanner.CameraScreen
import com.chirag.scanapp.presentation.scanner.CropScreen
import com.chirag.scanapp.presentation.scanner.ScanViewModel
import com.chirag.scanapp.presentation.scanner.ScannerEvent
import com.chirag.scanapp.presentation.search.SearchScreen

@Composable
fun AppNavGraph(pendingScanPages: PendingScanPagesHolder) {
    val navController = rememberNavController()
    val context = LocalContext.current

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val selectedNavIndex = Routes.navIndexFor(currentRoute)

    val onNavItemSelected: (Int) -> Unit = { index ->
        val target = Routes.tabs[index]
        if (currentRoute == target) {
            navController.popBackStack(target, inclusive = false)
        } else {
            navController.navigate(target) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = Routes.HOME,
    ) {
        composable(Routes.HOME) {
            HomeScreen(
                onStartScan = { navController.navigate(Routes.SCAN_GRAPH) },
                selectedNavIndex = selectedNavIndex,
                onNavItemSelected = onNavItemSelected,
                onDocumentClick = { docId ->
                    navController.navigate(Routes.document(docId))
                },
            )
        }

        composable(Routes.SEARCH) {
            SearchScreen(
                selectedNavIndex = selectedNavIndex,
                onNavItemSelected = onNavItemSelected,
            )
        }

        composable(Routes.FOLDERS) {
            FoldersScreen(
                selectedNavIndex = selectedNavIndex,
                onNavItemSelected = onNavItemSelected,
                onFolderClick = { folderId ->
                    navController.navigate(Routes.folderDetail(folderId))
                },
            )
        }

        composable(
            route = Routes.FOLDER_DETAIL,
            arguments = listOf(
                navArgument(Routes.ARG_FOLDER_ID) { type = NavType.StringType },
            ),
        ) {
            FolderDetailScreen(
                selectedNavIndex = selectedNavIndex,
                onNavItemSelected = onNavItemSelected,
                onBack = { navController.popBackStack() },
            )
        }

        composable(Routes.PROFILE) {
            ProfileScreen(
                selectedNavIndex = selectedNavIndex,
                onNavItemSelected = onNavItemSelected,
            )
        }

        composable(
            route = Routes.DOCUMENT,
            arguments = listOf(
                navArgument(Routes.ARG_DOCUMENT_ID) {
                    type = NavType.LongType
                    defaultValue = 0L
                },
            ),
        ) { backStackEntry ->
            val docId = backStackEntry.arguments?.getLong(Routes.ARG_DOCUMENT_ID) ?: 0L
            DocumentScreen(
                onBack = { navController.popBackStack(Routes.HOME, inclusive = false) },
                onAddPage = {
                    pendingScanPages.appendToDocumentId.value = docId
                    navController.navigate(Routes.SCAN_GRAPH)
                },
                pendingScanPages = pendingScanPages,
            )
        }

        navigation(
            startDestination = Routes.CAMERA,
            route = Routes.SCAN_GRAPH,
        ) {
            composable(Routes.CAMERA) { backStackEntry ->
                val scanViewModel = scanViewModel(navController, backStackEntry)
                ScanEventEffects(scanViewModel, navController, context)
                CameraScreen(
                    viewModel = scanViewModel,
                    onCaptured = { encodedPath ->
                        navController.navigate(Routes.crop(encodedPath))
                    },
                    onDone = { scanViewModel.saveSession() },
                    onClose = {
                        scanViewModel.clearSession()
                        navController.popBackStack(Routes.HOME, inclusive = false)
                    },
                )
            }

            composable(
                route = Routes.CROP,
                arguments = listOf(
                    navArgument(Routes.ARG_IMAGE_PATH) { type = NavType.StringType },
                ),
            ) { backStackEntry ->
                val scanViewModel = scanViewModel(navController, backStackEntry)
                ScanEventEffects(scanViewModel, navController, context)
                CropScreen(
                    encodedPath = backStackEntry.arguments
                        ?.getString(Routes.ARG_IMAGE_PATH)
                        .orEmpty(),
                    viewModel = scanViewModel,
                    onRetake = { navController.popBackStack() },
                    onContinue = {
                        val isAppending = pendingScanPages.appendToDocumentId.value != null
                        if (isAppending) {
                            // When appending pages from DocumentScreen's Add button, return to camera so user can scan more or finish
                            navController.popBackStack()
                        } else {
                            // First-time scan: automatically commit & open document screen
                            scanViewModel.saveSession()
                        }
                    },
                )
            }
        }
    }
}

/** One ScanViewModel shared by every destination inside the scan graph. */
@Composable
private fun scanViewModel(
    navController: NavHostController,
    currentEntry: NavBackStackEntry,
): ScanViewModel {
    val graphEntry = remember(currentEntry) {
        navController.getBackStackEntry(Routes.SCAN_GRAPH)
    }
    return hiltViewModel(viewModelStoreOwner = graphEntry)
}

@Composable
private fun ScanEventEffects(
    scanViewModel: ScanViewModel,
    navController: NavController,
    context: Context,
) {
    LaunchedEffect(scanViewModel) {
        scanViewModel.events.collect { event ->
            when (event) {
                is ScannerEvent.Saved -> {
                    val id = event.existingDocumentId
                    if (id == null) {
                        // Fresh document: open the (unsaved) document screen with the cached pages.
                        navController.navigate(Routes.document(0L)) {
                            popUpTo(Routes.SCAN_GRAPH) { inclusive = true }
                        }
                    } else {
                        // Append to an existing document: pop the scan graph back to it so the
                        // document screen can apply the newly scanned pages.
                        navController.popBackStack("document/$id", inclusive = false)
                    }
                }

                is ScannerEvent.Failed -> event.message.literalOrNull()?.let { message ->
                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
}
