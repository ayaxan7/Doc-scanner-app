package com.kagzio.doc.presentation.folders

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.kagzio.doc.presentation.home.model.DocumentUiModel
import com.kagzio.doc.presentation.theme.ScanAppTheme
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
        createdAt = 1000L,
    )

    @Test
    fun showsTheFolderTitleAndCount() {
        composeRule.setContent {
            ScanAppTheme {
                FolderDetailContent(
                    uiState = FolderDetailUiState(
                        isLoading = false,
                        title = "Bills",
                        documents = listOf(document),
                    ),
                    onBack = {},
                )
            }
        }

        composeRule.onNodeWithText("Bills").assertIsDisplayed()
        composeRule.onNodeWithText("Bills Folder").assertIsDisplayed()
        composeRule.onNodeWithText("1 File").assertIsDisplayed()
        composeRule.onNodeWithText("Sort").assertIsDisplayed()
    }

    @Test
    fun listsTheDocumentsOfTheFolder() {
        composeRule.setContent {
            ScanAppTheme {
                FolderDetailContent(
                    uiState = FolderDetailUiState(
                        isLoading = false,
                        title = "Bills",
                        documents = listOf(document),
                    ),
                    onBack = {},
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
                        title = "Bills",
                    ),
                    onBack = {},
                )
            }
        }

        composeRule.onNodeWithText("This folder is empty").assertIsDisplayed()
    }

    @Test
    fun theBackButtonPopsTheStack() {
        var popped = 0
        composeRule.setContent {
            ScanAppTheme {
                FolderDetailContent(
                    uiState = FolderDetailUiState(
                        isLoading = false,
                        title = "Bills",
                        documents = listOf(document),
                    ),
                    onBack = { popped++ },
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
                        title = "Bills",
                        error = com.kagzio.doc.core.ui.UiText.Literal("boom"),
                    ),
                    onBack = {},
                )
            }
        }

        composeRule.onNodeWithText("boom").assertIsDisplayed()
    }

    @Test
    fun clickingDocumentCardTriggersOnDocumentClick() {
        var clickedDocId: Long? = null
        composeRule.setContent {
            ScanAppTheme {
                FolderDetailContent(
                    uiState = FolderDetailUiState(
                        isLoading = false,
                        title = "Bills",
                        documents = listOf(document),
                    ),
                    onBack = {},
                    onDocumentClick = { docId, _, _ -> clickedDocId = docId },
                )
            }
        }

        composeRule.onNodeWithText("October Invoice").performClick()
        assertEquals(1L, clickedDocId)
    }

    @Test
    fun showsFolderLabelWithFileCount() {
        composeRule.setContent {
            ScanAppTheme {
                FolderDetailContent(
                    uiState = FolderDetailUiState(
                        isLoading = false,
                        title = "Legal",
                        documents = listOf(document, document.copy(id = "2", title = "Contract")),
                    ),
                    onBack = {},
                )
            }
        }

        composeRule.onNodeWithText("Legal Folder").assertIsDisplayed()
        composeRule.onNodeWithText("2 Files").assertIsDisplayed()
    }

    @Test
    fun clickingSortButtonOpensSortDropdown() {
        var selectedOption: FolderSortOption? = null
        composeRule.setContent {
            ScanAppTheme {
                FolderDetailContent(
                    uiState = FolderDetailUiState(
                        isLoading = false,
                        title = "Bills",
                        documents = listOf(document),
                    ),
                    onBack = {},
                    onSortSelected = { selectedOption = it },
                )
            }
        }

        composeRule.onNodeWithText("Sort").performClick()
        composeRule.onNodeWithText("Alphabetical (A to Z)").assertIsDisplayed()
        composeRule.onNodeWithText("Alphabetical (A to Z)").performClick()

        assertEquals(FolderSortOption.ALPHABETICAL_ASC, selectedOption)
    }
}
