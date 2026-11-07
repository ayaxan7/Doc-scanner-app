package com.chirag.scanapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.tooling.preview.Preview
import com.chirag.scanapp.presentation.navigation.AppNavGraph
import com.chirag.scanapp.presentation.home.HomeScreen
import com.chirag.scanapp.presentation.scanner.PendingScanPagesHolder
import com.chirag.scanapp.presentation.theme.PrimaryBlue
import com.chirag.scanapp.presentation.theme.ScanAppTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var pendingScanPages: PendingScanPagesHolder

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(
                PrimaryBlue.toArgb()
            )
        )
        setContent {
            ScanAppTheme(darkTheme = false) {
                AppNavGraph(pendingScanPages = pendingScanPages)
            }
        }
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun HomeScreenPreview() {
    ScanAppTheme(dynamicColor = false) {
        HomeScreen(onStartScan = {})
    }
}
