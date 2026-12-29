package com.kagzio.doc.presentation.navigation

import android.app.Activity
import android.content.Context
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import kotlinx.coroutines.launch
import com.kagzio.doc.presentation.compress.CompressDocScreen
import com.kagzio.doc.presentation.convert.ConvertFilesScreen
import com.kagzio.doc.presentation.split.SplitFileScreen
import com.kagzio.doc.presentation.document.DocumentScreen
import com.kagzio.doc.presentation.document.DocumentViewModel
import com.kagzio.doc.presentation.folders.FolderDetailScreen
import com.kagzio.doc.presentation.folders.FoldersScreen
import com.kagzio.doc.presentation.home.HomeScreen
import com.kagzio.doc.presentation.home.ImportViewModel
import com.kagzio.doc.presentation.home.buildImportFilePickerIntent
import com.kagzio.doc.presentation.about.AboutAppScreen
import com.kagzio.doc.presentation.about.PrivacyPolicyScreen
import com.kagzio.doc.presentation.about.TermsAndConditionsScreen
import com.kagzio.doc.presentation.about.ThirdPartyLicensesScreen
import com.kagzio.doc.presentation.settings.SettingsScreen
import com.kagzio.doc.presentation.trash.TrashScreen
import com.kagzio.doc.presentation.merge.MergePdfScreen
import com.kagzio.doc.presentation.ocr.OcrScreen
import com.kagzio.doc.presentation.profile.ProfileScreen
import com.kagzio.doc.presentation.auth.AuthScreen
import com.kagzio.doc.presentation.splash.SplashScreen
import com.kagzio.doc.presentation.support.HelpSupportScreen
import com.kagzio.doc.presentation.subscription.SubscriptionScreen
import com.kagzio.doc.presentation.scanner.ExternalOpenIntentHolder
import com.kagzio.doc.presentation.scanner.PendingScanPagesHolder
import com.kagzio.doc.presentation.scanner.CameraScreen
import com.kagzio.doc.presentation.scanner.CropScreen
import com.kagzio.doc.presentation.scanner.ScanViewModel
import com.kagzio.doc.presentation.scanner.ScannerEvent
import com.kagzio.doc.presentation.search.SearchScreen
import com.kagzio.doc.core.util.launchShareAppSheet
import com.kagzio.doc.core.review.AppReview
import com.kagzio.doc.presentation.theme.PrimaryBlue
import com.kagzio.doc.presentation.theme.TextDark
import com.kagzio.doc.presentation.theme.TextGray

private fun navigateFromMoreTools(navController: NavController, tool: String, file: String) {
    val route = when (tool) {
        "compress" -> Routes.CompressDoc.path
        "merge" -> Routes.MergePdf.path
        "convert" -> Routes.ConvertFiles.path
        "split" -> Routes.SplitFile.path
        else -> return
    }
    navController.navigate(route)
    // Store the final output on the destination entry so stale source files
    // cannot be reused when navigating back through the tool flow.
    navController.getBackStackEntry(route).savedStateHandle.set("tool_input", file)
}

@Composable
fun AppNavGraph(
    pendingScanPages: PendingScanPagesHolder,
    externalOpenIntentHolder: ExternalOpenIntentHolder
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val importViewModel = hiltViewModel<ImportViewModel>()
    val documentViewModel = hiltViewModel<DocumentViewModel>()
    val usageGateViewModel = hiltViewModel<UsageGateViewModel>()
    val currentUser by usageGateViewModel.user.collectAsState()
    val isImporting by importViewModel.isImporting.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    var showUsageLimitDialog by remember { mutableStateOf(false) }
    var deniedUsage by remember { mutableStateOf<com.kagzio.doc.data.auth.UsageStatusResponse?>(null) }
    val scope = rememberCoroutineScope()
    var usageCheckInProgress by remember { mutableStateOf(false) }

    fun completeProtectedTool(tool: String, bytesProcessed: Long, consume: Boolean = true) {
        scope.launch {
            usageGateViewModel.complete(tool, bytesProcessed, consume).onSuccess { usage ->
                if (usage?.tier == "anonymous" && !usage.unlimited && usage.remaining == 0) {
                    deniedUsage = usage
                    showUsageLimitDialog = true
                }
            }.onFailure { error ->
                Toast.makeText(
                    context,
                    error.message ?: "We couldn't update your usage. Please try again.",
                    Toast.LENGTH_LONG,
                ).show()
            }
        }
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val selectedNavIndex = Routes.navIndexFor(Routes.fromString(currentRoute))

    LaunchedEffect(usageGateViewModel) {
        usageGateViewModel.sessionExpired.collect {
            navController.navigate(Routes.Auth.path) {
                launchSingleTop = true
            }
        }
    }

    // Collect import events (from upload picker and external file opens) and open the document screen.
    LaunchedEffect(importViewModel) {
        importViewModel.events.collect { event ->
            when (event) {
                is ImportViewModel.ImportEvent.Ready -> {
                    if (!event.previewMode) completeProtectedTool("image-to-pdf", event.bytesProcessed)
                    // Imported files open read-only; scanning has its own edit-mode route.
                    navController.navigate(Routes.Document(0L, previewMode = true).path)
                }
                is ImportViewModel.ImportEvent.Failed -> {
                    Toast.makeText(context, event.message, Toast.LENGTH_LONG).show()
                    snackbarHostState.showSnackbar(event.message)
                }
            }
        }
    }

    // Full system file picker (PDFs, office documents and images), multi-select allowed.
    val filePickerLauncher = rememberLauncherForActivityResult(StartActivityForResult()) { result ->
        val data = result.data
        val resultCode = result.resultCode
        if (resultCode == Activity.RESULT_OK && data != null) {
            importViewModel.onFilesPicked(data)
        } else if (resultCode == Activity.RESULT_CANCELED) {
            // User dismissed the picker without choosing anything — silent.
        } else {
            scope.launch {
                snackbarHostState.showSnackbar("Could not open the selected file(s).")
            }
        }
    }

    fun runProtectedTool(tool: String, action: () -> Unit) {
        if (usageCheckInProgress) return
        usageCheckInProgress = true
        scope.launch {
            try {
                usageGateViewModel.precheck(tool)
                    .onSuccess { usage ->
                        if (usage.allowed) {
                            action()
                        } else {
                            deniedUsage = usage
                            showUsageLimitDialog = true
                        }
                    }
                    .onFailure { error ->
                        val message = error.message ?: "We couldn't check your usage. Please try again."
                        if (message.contains("free tries", ignoreCase = true) ||
                            message.contains("upgrade to premium", ignoreCase = true)
                        ) {
                            showUsageLimitDialog = true
                        } else {
                            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                            snackbarHostState.showSnackbar(message)
                        }
                    }
            } finally {
                usageCheckInProgress = false
            }
        }
    }

    fun ensureToolAccess(tool: String, action: () -> Unit) {
        if (usageGateViewModel.hasPending(tool)) {
            action()
        } else {
            runProtectedTool(tool, action)
        }
    }

    fun openMoreTool(tool: String, file: String) {
        if (tool == "summary") {
            navController.currentBackStackEntry?.savedStateHandle?.set("open_output_summary", true)
            importViewModel.onFilesPicked(
                android.content.Intent().setData(android.net.Uri.fromFile(java.io.File(file))),
                previewMode = true,
            )
        } else {
            runProtectedTool(tool) {
                navigateFromMoreTools(navController, tool, file)
            }
        }
    }

    val onStartScan = { runProtectedTool("ocr") { navController.navigate(Routes.ScanGraph.path) } }
    val onUpload = { runProtectedTool("image-to-pdf") { filePickerLauncher.launch(buildImportFilePickerIntent()) } }

    // Handle external "open with" intents (PDF/CSV from other apps). Lives at graph level so it runs
    // no matter which screen is visible when the intent arrives (cold or warm start).
    val externalIntent by externalOpenIntentHolder.intent.collectAsState()
    LaunchedEffect(externalIntent) {
        val intent = externalIntent ?: return@LaunchedEffect
        importViewModel.onFilesPicked(intent, previewMode = true)
        externalOpenIntentHolder.consume()
    }

    val onNavItemSelected: (Int) -> Unit = { index ->
        val target = Routes.tabs[index].path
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
        startDestination = Routes.Splash.path,
    ) {
        composable(Routes.Splash.path) {
            SplashScreen(onSessionResolved = { sessionExpired ->
                navController.navigate(if (sessionExpired) Routes.Auth.path else Routes.Home.path) {
                    popUpTo(Routes.Splash.path) { inclusive = true }
                    launchSingleTop = true
                }
            })
        }
        composable(Routes.Auth.path) {
            AuthScreen(
                onAuthenticated = {
                    navController.navigate(Routes.Home.path) {
                        popUpTo(navController.graph.id) { inclusive = true }
                        launchSingleTop = true
                    }
                },
            )
        }

        composable(Routes.Home.path) {
            LaunchedEffect(Unit) {
                AppReview.onHomeOpened(context) { navController.currentDestination?.route == Routes.Home.path }
            }
            HomeScreen(
                onStartScan = onStartScan,
                onUpload = onUpload,
                onSplitFile = { runProtectedTool("split") { navController.navigate(Routes.SplitFile.path) } },
                onMergePdf = { runProtectedTool("merge") { navController.navigate(Routes.MergePdf.path) } },
                onCompressDoc = { runProtectedTool("compress") { navController.navigate(Routes.CompressDoc.path) } },
                onConvertFiles = { runProtectedTool("convert") { navController.navigate(Routes.ConvertFiles.path) } },
                onOcr = { runProtectedTool("ocr") { navController.navigate(Routes.Ocr.path) } },
                onAiTools = { navController.navigate(Routes.AiTools.path) },
                onDocsClick = { navController.navigate(Routes.Docs.path) },
                selectedNavIndex = selectedNavIndex,
                onNavItemSelected = onNavItemSelected,
                onDocumentClick = { docId ->
                    navController.navigate(Routes.Document(docId, previewMode = true).path)
                },
                snackbarHostState = snackbarHostState,
            )
        }

        composable(Routes.Search.path) {
            SearchScreen(
                selectedNavIndex = selectedNavIndex,
                onNavItemSelected = onNavItemSelected,
                onBack = {
                    navController.popBackStack(Routes.Home.path, inclusive = false)
                },
                onStartScan = onStartScan,
                onUpload = onUpload,
                onDocumentClick = { docId ->
                    navController.navigate(Routes.Document(docId, previewMode = true).path)
                },
            )
        }

        composable(Routes.Folders.path) {
            FoldersScreen(
                selectedNavIndex = selectedNavIndex,
                onNavItemSelected = onNavItemSelected,
                onFolderClick = { folderId ->
                    navController.navigate(Routes.FolderDetail(folderId).path)
                },
                onBack = {
                    navController.popBackStack(Routes.Home.path, inclusive = false)
                },
                onStartScan = onStartScan,
                onUpload = onUpload,
            )
        }

        composable(
            route = Routes.FolderDetail("").template,
            arguments = listOf(
                navArgument(ARG_FOLDER_ID) { type = NavType.StringType },
            ),
        ) {
            FolderDetailScreen(
                selectedNavIndex = selectedNavIndex,
                onNavItemSelected = onNavItemSelected,
                onBack = { navController.popBackStack() },
                onDocumentClick = { docId ->
                    navController.navigate(Routes.Document(docId, previewMode = true).path)
                },
            )
        }

        composable(Routes.Profile.path) {
            ProfileScreen(
                selectedNavIndex = selectedNavIndex,
                onNavItemSelected = onNavItemSelected,
                onStartScan = onStartScan,
                onUpload = onUpload,
                onAboutApp = { navController.navigate(Routes.AboutApp.path) },
                onSettings = { navController.navigate(Routes.Settings.path) },
                onTrash = { navController.navigate(Routes.Trash.path) },
                onSubscription = { navController.navigate(if (currentUser == null) Routes.Auth.path else Routes.Subscription.path) },
                onSignIn = { navController.navigate(Routes.Auth.path) },
                onHelpSupport = { navController.navigate(Routes.HelpSupport.path) },
                onShareApp = { launchShareAppSheet(context) },
                onSignOut = {
                    navController.navigate(Routes.Home.path) {
                        popUpTo(navController.graph.id) { inclusive = true }
                        launchSingleTop = true
                    }
                },
            )
        }

        composable(Routes.Settings.path) {
            SettingsScreen(
                onSignIn = { navController.navigate(Routes.Auth.path) },
                onBack = { navController.popBackStack() },
                onShareApp = { launchShareAppSheet(context) },
            )
        }

        composable(Routes.Subscription.path) {
            SubscriptionScreen(
                onBack = { navController.popBackStack() },
                selectedNavIndex = selectedNavIndex,
                onNavItemSelected = onNavItemSelected,
            )
        }

        composable(Routes.Trash.path) {
            TrashScreen(
                onBack = { navController.popBackStack() },
            )
        }

        composable(Routes.HelpSupport.path) {
            HelpSupportScreen(onBack = { navController.popBackStack() })
        }

        composable(Routes.Docs.path) {
            com.kagzio.doc.presentation.docs.DocsScreen(
                onBack = { navController.popBackStack() },
                onToolGuideClick = { toolId ->
                    navController.navigate(Routes.ToolDocs(toolId, fromTool = false).path)
                },
            )
        }

        composable(
            route = Routes.ToolDocs("", false).template,
            arguments = listOf(
                navArgument("toolId") { type = NavType.StringType },
                navArgument("fromTool") {
                    type = NavType.BoolType
                    defaultValue = false
                },
            ),
        ) { backStackEntry ->
            val toolId = backStackEntry.arguments?.getString("toolId").orEmpty()
            val fromTool = backStackEntry.arguments?.getBoolean("fromTool") ?: false
            com.kagzio.doc.presentation.docs.ToolGuideScreen(
                toolId = toolId,
                fromInsideTool = fromTool,
                onBack = { navController.popBackStack() },
                onOpenTool = { id ->
                    when (id) {
                        "scan" -> onStartScan()
                        "upload" -> onUpload()
                        "split" -> runProtectedTool("split") { navController.navigate(Routes.SplitFile.path) }
                        "merge" -> runProtectedTool("merge") { navController.navigate(Routes.MergePdf.path) }
                        "compress" -> runProtectedTool("compress") { navController.navigate(Routes.CompressDoc.path) }
                        "convert" -> runProtectedTool("convert") { navController.navigate(Routes.ConvertFiles.path) }
                        "ocr" -> runProtectedTool("ocr") { navController.navigate(Routes.Ocr.path) }
                        "extract_form" -> runProtectedTool("ai-extract") { navController.navigate(Routes.ExtractForm.path) }
                        "extract_table" -> runProtectedTool("ai-extract") { navController.navigate(Routes.ExtractTable.path) }
                        "ai_signature" -> runProtectedTool("ai-signature") { navController.navigate(Routes.SignatureComparison.path) }
                        "ai_chat" -> navController.popBackStack(Routes.Home.path, inclusive = false)
                    }
                },
            )
        }

        composable(Routes.AboutApp.path) {
            AboutAppScreen(
                onBack = { navController.popBackStack() },
                onRateApp = { AppReview.rateApp(context) },
                onTermsConditions = { navController.navigate(Routes.TermsAndConditions.path) },
                onThirdPartyLicenses = { navController.navigate(Routes.ThirdPartyLicenses.path) },
                onPrivacyPolicy = { navController.navigate(Routes.PrivacyPolicy.path) },
                onShareNow = { launchShareAppSheet(context) },
            )
        }

        composable(Routes.TermsAndConditions.path) {
            TermsAndConditionsScreen(
                onBack = { navController.popBackStack() },
            )
        }

        composable(Routes.PrivacyPolicy.path) {
            PrivacyPolicyScreen(
                onBack = { navController.popBackStack() },
            )
        }

        composable(Routes.ThirdPartyLicenses.path) {
            ThirdPartyLicensesScreen(
                onBack = { navController.popBackStack() },
            )
        }

        composable(Routes.MergePdf.path) { entry ->
            MergePdfScreen(
                onBack = { navController.popBackStack() },
                onHelpClick = { navController.navigate(Routes.ToolDocs("merge", fromTool = true).path) },
                onCompleted = { completeProtectedTool("merge", it) },
                onBeforeOperate = { next -> ensureToolAccess("merge", next) },
                initialFile = entry.savedStateHandle.get<String>("tool_input"),
                onMoreTool = { tool, file -> openMoreTool(tool, file) },
            )
        }

        composable(Routes.CompressDoc.path) { entry ->
            CompressDocScreen(
                onBack = { navController.popBackStack() },
                onHelpClick = { navController.navigate(Routes.ToolDocs("compress", fromTool = true).path) },
                onCompleted = { completeProtectedTool("compress", it) },
                onBeforeOperate = { next -> ensureToolAccess("compress", next) },
                initialFile = entry.savedStateHandle.get<String>("tool_input"),
                onMoreTool = { tool, file -> openMoreTool(tool, file) },
            )
        }

        composable(Routes.ConvertFiles.path) { entry ->
            ConvertFilesScreen(
                onBack = { navController.popBackStack() },
                onHelpClick = { navController.navigate(Routes.ToolDocs("convert", fromTool = true).path) },
                onCompleted = { completeProtectedTool("convert", it) },
                onBeforeOperate = { next -> ensureToolAccess("convert", next) },
                initialFile = entry.savedStateHandle.get<String>("tool_input"),
                onMoreTool = { tool, file -> openMoreTool(tool, file) },
            )
        }

        composable(Routes.SplitFile.path) { entry ->
            SplitFileScreen(
                onBack = { navController.popBackStack() },
                onHelpClick = { navController.navigate(Routes.ToolDocs("split", fromTool = true).path) },
                onCompleted = { completeProtectedTool("split", it) },
                onBeforeOperate = { next -> ensureToolAccess("split", next) },
                initialFile = entry.savedStateHandle.get<String>("tool_input"),
                onMoreTool = { tool, file -> openMoreTool(tool, file) },
            )
        }

        composable(Routes.Ocr.path) {
            OcrScreen(
                onBack = { navController.popBackStack() },
                onHelpClick = { navController.navigate(Routes.ToolDocs("ocr", fromTool = true).path) },
                onMoreTool = { tool, file -> openMoreTool(tool, file) },
                onBeforeSummary = { next -> runProtectedTool("ai-summary", next) },
                onSummaryCompleted = { bytes -> completeProtectedTool("ai-summary", bytes) },
            )
        }

        composable(
            route = Routes.Document(0L).template,
            arguments = listOf(
                navArgument(ARG_DOCUMENT_ID) {
                    type = NavType.LongType
                    defaultValue = 0L
                },
                navArgument(ARG_PREVIEW_MODE) {
                    type = NavType.BoolType
                    defaultValue = false
                },
            ),
        ) { backStackEntry ->
            val docId = backStackEntry.arguments?.getLong(ARG_DOCUMENT_ID) ?: 0L
            val previewMode = backStackEntry.arguments?.getBoolean(ARG_PREVIEW_MODE) ?: false
            DocumentScreen(
                initialSummary = remember(backStackEntry) { navController.previousBackStackEntry?.savedStateHandle?.remove<Boolean>("open_output_summary") == true },
                onBack = { navController.popBackStack() },
                onNavigateHome = { navController.popBackStack(Routes.Home.path, inclusive = false) },
                onAddPage = {
                    runProtectedTool("ocr") {
                        pendingScanPages.appendToDocumentId.value = docId
                        navController.navigate(Routes.ScanGraph.path)
                    }
                },
                pendingScanPages = pendingScanPages,
                onCsvTextChanged = documentViewModel::updateCsvText,
                onXlsxCellChanged = documentViewModel::updateXlsxCell,
                previewMode = previewMode,
                onHelpClick = { toolId -> navController.navigate(Routes.ToolDocs(toolId, fromTool = true).path) },
                onAskAiClick = {
                    navController.navigate(Routes.AiChat.path)
                },
                onBeforeSummary = { next -> runProtectedTool("ai-summary", next) },
                onSummaryCompleted = { bytes -> completeProtectedTool("ai-summary", bytes) },
            )
        }

        composable(Routes.AiChat.path) {
            com.kagzio.doc.presentation.chat.DocumentChatScreen(
                onBack = { navController.popBackStack() },
                onHelpClick = { navController.navigate(Routes.ToolDocs("ai_chat", fromTool = true).path) },
                onUpgrade = {
                    navController.navigate(if (currentUser == null) Routes.Auth.path else Routes.Subscription.path)
                },
                onCompleted = { bytes ->
                    scope.launch {
                        usageGateViewModel.recordToolCompletionStats("ai-chat", bytes)
                    }
                },
            )
        }

        composable(Routes.AiTools.path) {
            com.kagzio.doc.presentation.aitools.AiToolsScreen(
                onBack = { navController.popBackStack() },
                onExtractFormClick = {
                    runProtectedTool("ai-extract") { navController.navigate(Routes.ExtractForm.path) }
                },
                onExtractTableClick = {
                    runProtectedTool("ai-extract") { navController.navigate(Routes.ExtractTable.path) }
                },
                onSignatureComparisonClick = {
                    runProtectedTool("ai-signature") { navController.navigate(Routes.SignatureComparison.path) }
                },
            )
        }

        composable(Routes.ExtractForm.path) {
            com.kagzio.doc.presentation.aitools.ExtractFormScreen(
                onBack = { navController.popBackStack() },
                onHelpClick = { navController.navigate(Routes.ToolDocs("extract_form", fromTool = true).path) },
                onCompleted = { bytes -> completeProtectedTool("ai-extract", bytes) },
                onBeforeOperate = { next -> ensureToolAccess("ai-extract", next) },
            )
        }

        composable(Routes.ExtractTable.path) {
            com.kagzio.doc.presentation.aitools.ExtractTableScreen(
                onBack = { navController.popBackStack() },
                onHelpClick = { navController.navigate(Routes.ToolDocs("extract_table", fromTool = true).path) },
                onCompleted = { bytes -> completeProtectedTool("ai-extract", bytes) },
                onBeforeOperate = { next -> ensureToolAccess("ai-extract", next) },
            )
        }

        composable(Routes.SignatureComparison.path) {
            com.kagzio.doc.presentation.aitools.SignatureComparisonScreen(
                onBack = { navController.popBackStack() },
                onHelpClick = { navController.navigate(Routes.ToolDocs("ai_signature", fromTool = true).path) },
                onAskAiClick = {
                    navController.navigate(Routes.AiChat.path)
                },
                onCompleted = { bytes -> completeProtectedTool("ai-signature", bytes, consume = false) },
                onBeforeOperate = { next -> ensureToolAccess("ai-signature", next) },
            )
        }

        navigation(
            startDestination = Routes.Camera.path,
            route = Routes.ScanGraph.path,
        ) {
            composable(Routes.Camera.path) { backStackEntry ->
                val scanViewModel = scanViewModel(navController, backStackEntry)
                ScanEventEffects(scanViewModel, navController, context) {
                    completeProtectedTool("ocr", it)
                }
                CameraScreen(
                    viewModel = scanViewModel,
                    onCaptured = scanViewModel::onPageCaptured,
                    onDone = { scanViewModel.saveSession() },
                    onClose = {
                        scanViewModel.clearSession()
                        navController.popBackStack(Routes.Home.path, inclusive = false)
                    },
                )
            }

            composable(
                route = Routes.Crop("").template,
                arguments = listOf(
                    navArgument(ARG_IMAGE_PATH) { type = NavType.StringType },
                ),
            ) { backStackEntry ->
                val scanViewModel = scanViewModel(navController, backStackEntry)
                ScanEventEffects(scanViewModel, navController, context) {
                    completeProtectedTool("ocr", it)
                }
                CropScreen(
                    encodedPath = backStackEntry.arguments
                        ?.getString(ARG_IMAGE_PATH)
                        .orEmpty(),
                    viewModel = scanViewModel,
                    onRetake = { navController.popBackStack() },
                    onContinue = {
                        val isAppending = pendingScanPages.appendToDocumentId.value != null
                        if (isAppending) {
                            // When appending pages from DocumentScreen's Add button, return to camera so user can scan more or finish
                            navController.popBackStack()
                        } else {
                            // Fresh scan: return to camera so user can scan additional pages.
                            // Tapping "Done" in CameraScreen commits the session and opens the document.
                            navController.popBackStack()
                        }
                    },
                )
            }
        }
    }

    if (isImporting) {
        com.kagzio.doc.presentation.document.components.AnalysingScreen(
            messages = listOf("Preparing your document…", "Loading your file…"),
        )
    }

    if (showUsageLimitDialog) {
        UsageLimitDialog(
            guest = currentUser == null,
            usage = deniedUsage,
            onUpgrade = {
                showUsageLimitDialog = false
                navController.navigate(if (currentUser == null) Routes.Auth.path else Routes.Subscription.path)
            },
            onDismiss = { showUsageLimitDialog = false },
        )
    }
}

@Composable
private fun UsageLimitDialog(
    guest: Boolean,
    usage: com.kagzio.doc.data.auth.UsageStatusResponse?,
    onUpgrade: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (usage?.reason == "PLAN_LIMIT_REACHED") "Plan limit reached" else "Free limit reached",
                color = TextDark,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Text(
                text = when {
                    usage?.reason == "PLAN_LIMIT_REACHED" -> "You have used your plan's daily ${if (usage.plan?.limitType == "time") "access time" else "job allowance"}. Wait for the daily reset or choose another plan."
                    usage?.toolNotIncluded == true -> "This tool is not included in your plan, and your free allowance is used up. Choose a plan that includes it."
                    guest -> "You have used your free guest trials for this period. Sign in or create an account to continue with your account's free allowance."
                    else -> "You have used all your free attempts for this period. Upgrade to Premium to continue using this tool."
                },
                color = TextDark.copy(alpha = .78f),
                fontSize = 14.sp,
                lineHeight = 20.sp,
            )
        },
        confirmButton = {
            Button(
                onClick = onUpgrade,
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                shape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp),
            ) {
                Text(if (guest) "Sign in to continue" else "Upgrade to Premium")
            }
        },
        containerColor = Color.White,
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = "Not now",
                    color = TextGray,
                    textDecoration = TextDecoration.Underline,
                    fontSize = 12.sp
                )
            }
        },
    )
}

/** One ScanViewModel shared by every destination inside the scan graph. */
@Composable
private fun scanViewModel(
    navController: NavHostController,
    currentEntry: NavBackStackEntry,
): ScanViewModel {
    val graphEntry = remember(currentEntry) {
        navController.getBackStackEntry(Routes.ScanGraph.path)
    }
    return hiltViewModel(viewModelStoreOwner = graphEntry)
}

@Composable
private fun ScanEventEffects(
    scanViewModel: ScanViewModel,
    navController: NavController,
    context: Context,
    onCompleted: (Long) -> Unit,
) {
    LaunchedEffect(scanViewModel) {
        scanViewModel.events.collect { event ->
            when (event) {
                is ScannerEvent.Saved -> {
                    onCompleted(event.pagePaths.distinct().sumOf { java.io.File(it).length() })
                    val id = event.existingDocumentId
                    if (id == null) {
                        // Fresh document: open the (unsaved) document screen with the cached pages.
                        navController.navigate(Routes.Document(0L, previewMode = false).path) {
                            popUpTo(Routes.ScanGraph.path) { inclusive = true }
                        }
                    } else {
                        // Append to an existing document: pop the scan graph back to it so the
                        // document screen can apply the newly scanned pages.
                        navController.popBackStack(Routes.ScanGraph.path, inclusive = true)
                    }
                }

                is ScannerEvent.Failed -> event.message.literalOrNull()?.let { message ->
                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
}
