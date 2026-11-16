package com.chirag.scanapp.presentation.folders

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.chirag.scanapp.domain.model.Folder
import com.chirag.scanapp.presentation.theme.ScanAppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class FoldersContentTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun showsMockFoldersWhenEmpty() {
        composeRule.setContent {
            ScanAppTheme {
                FoldersContent(
                    uiState = FoldersUiState(isLoading = false),
                    onFolderClick = {},
                    selectedNavIndex = 2,
                    onNavItemSelected = {},
                )
            }
        }

        composeRule.onNodeWithText("Notes").assertIsDisplayed()
        composeRule.onNodeWithText("Bills").assertIsDisplayed()
        composeRule.onNodeWithText("Documents").assertExists()
        composeRule.onNodeWithText("IDs").assertExists()
        composeRule.onNodeWithText("Receipts").assertExists()
        composeRule.onNodeWithText("Create Folder").assertExists()
    }

    @Test
    fun listsEveryFolderWithItsCount() {
        composeRule.setContent {
            ScanAppTheme {
                FoldersContent(
                    uiState = FoldersUiState(
                        isLoading = false,
                        folders = listOf(
                            Folder("2026-10", "October 2026", 3),
                            Folder("2026-09", "September 2026", 1),
                        ),
                    ),
                    onFolderClick = {},
                    selectedNavIndex = 2,
                    onNavItemSelected = {},
                )
            }
        }

        composeRule.onNodeWithText("October 2026").assertIsDisplayed()
        composeRule.onNodeWithText("3 Files").assertIsDisplayed()
        composeRule.onNodeWithText("September 2026").assertIsDisplayed()
        composeRule.onNodeWithText("1 Files").assertIsDisplayed()
    }

    @Test
    fun tappingAFolderOpensIt() {
        var opened: String? = null
        composeRule.setContent {
            ScanAppTheme {
                FoldersContent(
                    uiState = FoldersUiState(
                        isLoading = false,
                        folders = listOf(Folder("2026-10", "October 2026", 2)),
                    ),
                    onFolderClick = { opened = it },
                    selectedNavIndex = 2,
                    onNavItemSelected = {},
                )
            }
        }

        composeRule.onNodeWithText("October 2026").performClick()

        assertEquals("2026-10", opened)
    }

    @Test
    fun showsABrokenStreamMessage() {
        composeRule.setContent {
            ScanAppTheme {
                FoldersContent(
                    uiState = FoldersUiState(
                        isLoading = false,
                        error = com.chirag.scanapp.core.ui.UiText.Literal("no database"),
                    ),
                    onFolderClick = {},
                    selectedNavIndex = 2,
                    onNavItemSelected = {},
                )
            }
        }

        composeRule.onNodeWithText("no database").assertIsDisplayed()
    }

    @Test
    fun tappingTheProfileTabReportsItsIndex() {
        var selected = -1
        composeRule.setContent {
            ScanAppTheme {
                FoldersContent(
                    uiState = FoldersUiState(isLoading = false),
                    onFolderClick = {},
                    selectedNavIndex = 2,
                    onNavItemSelected = { selected = it },
                )
            }
        }

        composeRule.onNodeWithContentDescription("Profile").performClick()

        assertEquals(3, selected)
    }
}
