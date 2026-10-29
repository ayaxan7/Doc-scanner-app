package com.chirag.scanapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.chirag.scanapp.presentation.navigation.AppNavGraph
import com.chirag.scanapp.presentation.home.HomeScreen
import com.chirag.scanapp.presentation.theme.ScanAppTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ScanAppTheme(darkTheme = false) {
                AppNavGraph()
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
