package com.chirag.scanapp.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.chirag.scanapp.presentation.ui.screens.homescreen.HomeScreen
import com.chirag.scanapp.presentation.ui.screens.scan.CameraScreen
import com.chirag.scanapp.presentation.ui.screens.scan.CropScreen
import com.chirag.scanapp.presentation.ui.screens.scan.ScanViewModel

@Composable
fun AppNavGraph() {
    val navController = rememberNavController()
    val scanViewModel: ScanViewModel = viewModel()

    NavHost(
        navController = navController,
        startDestination = "home"
    ) {
        composable("home") {
            HomeScreen(
                onStartScan = {
                    scanViewModel.resetSession()
                    navController.navigate("camera")
                }
            )
        }

        composable("camera") {
            CameraScreen(
                viewModel = scanViewModel,
                onCaptured = { encodedPath ->
                    navController.navigate("crop/$encodedPath")
                },
                onDone = {
                    scanViewModel.saveSession {
                        navController.popBackStack("home", inclusive = false)
                    }
                },
                onClose = {
                    scanViewModel.resetSession()
                    navController.popBackStack("home", inclusive = false)
                }
            )
        }

        composable(
            route = "crop/{imagePath}",
            arguments = listOf(navArgument("imagePath") { type = NavType.StringType })
        ) { backStackEntry ->
            val encodedPath = backStackEntry.arguments?.getString("imagePath").orEmpty()
            CropScreen(
                encodedPath = encodedPath,
                viewModel = scanViewModel,
                onRetake = { navController.popBackStack() },
                onContinue = { navController.popBackStack() }
            )
        }
    }
}
