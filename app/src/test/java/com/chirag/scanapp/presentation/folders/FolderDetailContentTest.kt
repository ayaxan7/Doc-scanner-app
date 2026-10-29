package com.chirag.scanapp.presentation.folders

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.chirag.scanapp.presentation.home.model.DocumentUiModel
import com.chirag.scanapp.presentation.theme.ScanAppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class FolderDetailContentTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val document = DocumentUiModel(
        id = "1",
        title = "October Invoice",
        date = "14 Oct 2026, 10:30 AM",
        size = "2 KB",
        tag = "2 pages",
        tagColor = androidx.compose.ui.graphics.Color.Blue,
        tagBg = androidx.compose.ui.graphics.Color.Cyan,
    )

    @Test
    fun showsTheFolderTitleAndCount() {
        composeRule.setContent {
            ScanAppTheme {
                FolderDetailContent(
                    uiState = FolderDetailUiState(
                        isLoading = false,
                        title = "October 2026",
                        documents = listOf(document),
                    ),
                    onBack = {},
                    selectedNavIndex = 2,
                    onNavItemSelected = {},
                )
            }
        }

        composeRule.onNodeWithText("October 2026").assertIsDisplayed()
        composeRule.onNodeWithText("1 document").assertIsDisplayed()
    }

    @Test
    fun listsTheDocumentsOfTheFolder() {
        composeRule.setContent {
            ScanAppTheme {
                FolderDetailContent(
                    uiState = FolderDetailUiState(
                        isLoading = false,
                        title = "October 2026",
                        documents = listOf(document),
                    ),
                    onBack = {},
                    selectedNavIndex = 2,
                    onNavItemSelected = {},
                )
            }
        }

        composeRule.onNodeWithText("October Invoice").assertIsDisplayed()
        composeRule.onNodeWithText("2 pages").assertIsDisplayed()
    }

    @Test
    fun showsAnEmptyFolderMessage() {
        composeRule.setContent {
            ScanAppTheme {
                FolderDetailContent(
                    uiState = FolderDetailUiState(
                        isLoading = false,
                        title = "October 2026",
                    ),
                    onBack = {},
                    selectedNavIndex = 2,
                    onNavItemSelected = {},
                )
            }
        }

        composeRule.onNodeWithText("This folder is empty").assertIsDisplayed()
        composeRule.onNodeWithText("0 documents").assertIsDisplayed()
    }

    @Test
    fun theBackButtonPopsTheStack() {
        var popped = 0
        composeRule.setContent {
            ScanAppTheme {
                FolderDetailContent(
                    uiState = FolderDetailUiState(
                        isLoading = false,
                        title = "October 2026",
                        documents = listOf(document),
                    ),
                    onBack = { popped++ },
                    selectedNavIndex = 2,
                    onNavItemSelected = {},
                )
            }
        }

        composeRule.onNodeWithContentDescription("Back").performClick()

        assertEquals(1, popped)
    }

    @Test
    fun showsABrokenStreamMessage() {
        composeRule.setContent {
            ScanAppTheme {
                FolderDetailContent(
                    uiState = FolderDetailUiState(
                        isLoading = false,
                        title = "October 2026",
                        error = com.chirag.scanapp.core.ui.UiText.Literal("boom"),
                    ),
                    onBack = {},
                    selectedNavIndex = 2,
                    onNavItemSelected = {},
                )
            }
        }

        composeRule.onNodeWithText("boom").assertIsDisplayed()
    }
}
