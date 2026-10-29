package com.chirag.scanapp.presentation.profile

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.chirag.scanapp.presentation.theme.ScanAppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ProfileContentTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val loadedState = ProfileUiState(
        documentCount = 8,
        pageCount = 24,
        storageBytes = 5_120L,
        appVersion = "1.0",
        isLoading = false,
    )

    @Test
    fun showsTheLibraryStats() {
        composeRule.setContent {
            ScanAppTheme {
                ProfileContent(
                    uiState = loadedState,
                    selectedNavIndex = 3,
                    onNavItemSelected = {},
                )
            }
        }

        composeRule.onNodeWithText("Documents").assertIsDisplayed()
        composeRule.onNodeWithText("8").assertIsDisplayed()
        composeRule.onNodeWithText("Pages").assertIsDisplayed()
        composeRule.onNodeWithText("24").assertIsDisplayed()
        composeRule.onNodeWithText("Storage").assertIsDisplayed()
        composeRule.onNodeWithText("5 KB").assertIsDisplayed()
    }

    @Test
    fun showsTheAppVersion() {
        composeRule.setContent {
            ScanAppTheme {
                ProfileContent(
                    uiState = loadedState,
                    selectedNavIndex = 3,
                    onNavItemSelected = {},
                )
            }
        }

        composeRule.onNodeWithText("App version").assertIsDisplayed()
        composeRule.onNodeWithText("1.0").assertIsDisplayed()
    }

    @Test
    fun showsTheWorkspaceBranding() {
        composeRule.setContent {
            ScanAppTheme {
                ProfileContent(
                    uiState = loadedState,
                    selectedNavIndex = 3,
                    onNavItemSelected = {},
                )
            }
        }

        composeRule.onNodeWithText("ScanApp").assertIsDisplayed()
        composeRule.onNodeWithText("Your scanning workspace").assertIsDisplayed()
    }

    @Test
    fun tappingTheHomeTabReportsItsIndex() {
        var selected = -1
        composeRule.setContent {
            ScanAppTheme {
                ProfileContent(
                    uiState = loadedState,
                    selectedNavIndex = 3,
                    onNavItemSelected = { selected = it },
                )
            }
        }

        composeRule.onNodeWithContentDescription("Home").performClick()

        assertEquals(0, selected)
    }

    @Test
    fun aFreshAccountShowsZeros() {
        composeRule.setContent {
            ScanAppTheme {
                ProfileContent(
                    uiState = ProfileUiState(appVersion = "1.0", isLoading = false),
                    selectedNavIndex = 3,
                    onNavItemSelected = {},
                )
            }
        }

        composeRule.onNodeWithText("Documents").assertIsDisplayed()
        composeRule.onNodeWithText("Storage").assertIsDisplayed()
        composeRule.onNodeWithText("0 B").assertIsDisplayed()
        val zeros = composeRule.onAllNodesWithText("0").fetchSemanticsNodes()
        assertEquals(2, zeros.size)
    }
}
