package com.kagzio.doc.presentation.home

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.kagzio.doc.presentation.theme.ScanAppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class HomeContentTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val emptyState = HomeUiState(isLoading = false)

    @Test
    fun showsTheToolsSection() {
        composeRule.setContent {
            ScanAppTheme {
                HomeContent(
                    uiState = emptyState,
                    onStartScan = {},
                    selectedNavIndex = 0,
                    onNavItemSelected = {},
                )
            }
        }

        composeRule.onNodeWithText("Tools").assertIsDisplayed()
        composeRule.onNodeWithText("More tools").assertIsDisplayed()
        composeRule.onNodeWithText("Convert").assertDoesNotExist()
        composeRule.onNodeWithText("OCR").assertDoesNotExist()

        composeRule.onNodeWithText("More tools").performClick()
        composeRule.onNodeWithText("Less").assertIsDisplayed()
        composeRule.onNodeWithText("Convert").assertExists()
        composeRule.onNodeWithText("OCR").assertExists()

        composeRule.onNodeWithText("Less").performClick()
        composeRule.onNodeWithText("More tools").assertIsDisplayed()
    }

    @Test
    fun showsTheAiBanner() {
        composeRule.setContent {
            ScanAppTheme {
                HomeContent(
                    uiState = emptyState,
                    onStartScan = {},
                    selectedNavIndex = 0,
                    onNavItemSelected = {},
                )
            }
        }

        composeRule.onNodeWithText("AI-Powered Smart Tags").assertIsDisplayed()
    }

    @Test
    fun tappingScanNowStartsAScan() {
        var started = 0
        composeRule.setContent {
            ScanAppTheme {
                HomeContent(
                    uiState = emptyState,
                    onStartScan = { started++ },
                    selectedNavIndex = 0,
                    onNavItemSelected = {},
                )
            }
        }

        composeRule.onNodeWithText("Scan Now").performClick()

        assertEquals(1, started)
    }

    @Test
    fun doesNotShowRecentDocumentsWhenEmpty() {
        composeRule.setContent {
            ScanAppTheme {
                HomeContent(
                    uiState = emptyState,
                    onStartScan = {},
                    selectedNavIndex = 0,
                    onNavItemSelected = {},
                )
            }
        }

        composeRule.onNodeWithText("Recent Documents").assertDoesNotExist()
    }

    @Test
    fun storedDocumentsReplaceTheSamples() {
        val document = com.kagzio.doc.presentation.home.model.DocumentUiModel(
            id = "9",
            title = "My Real Scan",
            date = "14 Oct 2026, 10:30 AM",
            size = "1.0 MB",
            tag = "1 page",
            tagColor = androidx.compose.ui.graphics.Color.Blue,
            tagBg = androidx.compose.ui.graphics.Color.Cyan,
        )

        composeRule.setContent {
            ScanAppTheme {
                HomeContent(
                    uiState = HomeUiState(isLoading = false, documents = listOf(document)),
                    onStartScan = {},
                    selectedNavIndex = 0,
                    onNavItemSelected = {},
                )
            }
        }

        composeRule
            .onAllNodes(hasScrollAction())
            .onFirst()
            .performScrollToNode(hasText("My Real Scan"))

        composeRule.onNodeWithText("My Real Scan").assertIsDisplayed()
    }

    @Test
    fun notificationsIconIsReachable() {
        composeRule.setContent {
            ScanAppTheme {
                HomeContent(
                    uiState = emptyState,
                    onStartScan = {},
                    selectedNavIndex = 0,
                    onNavItemSelected = {},
                )
            }
        }

        composeRule.onNodeWithContentDescription("Notifications").assertIsDisplayed()
    }
}
