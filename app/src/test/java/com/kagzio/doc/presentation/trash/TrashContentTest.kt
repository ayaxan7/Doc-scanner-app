package com.kagzio.doc.presentation.trash

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.kagzio.doc.presentation.theme.ScanAppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class TrashContentTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val sampleItems = listOf(
        TrashItemUiModel(
            id = 1L,
            title = "Starbucks Seattle",
            subtitle = "May 12, 2024 • 2.4 MB",
            tag = "Bill",
            thumbnailPath = null,
        ),
    )

    @Test
    fun showsTrashItems() {
        composeRule.setContent {
            ScanAppTheme {
                TrashContent(
                    uiState = TrashUiState(documents = sampleItems),
                )
            }
        }

        composeRule.onNodeWithText("Trash").assertIsDisplayed()
        composeRule.onNodeWithText("Starbucks Seattle").assertIsDisplayed()
        composeRule.onNodeWithText("May 12, 2024 • 2.4 MB").assertIsDisplayed()
        composeRule.onNodeWithText("Bill").assertIsDisplayed()
        composeRule.onNodeWithText("Restore").assertIsDisplayed()
        composeRule.onNodeWithText("Delete").assertIsDisplayed()
    }

    @Test
    fun doesNotShowBottomBarOrFloatingActionButtons() {
        composeRule.setContent {
            ScanAppTheme {
                TrashContent(
                    uiState = TrashUiState(documents = sampleItems),
                )
            }
        }

        composeRule.onNodeWithText("Home").assertDoesNotExist()
        composeRule.onNodeWithText("Profile").assertDoesNotExist()
    }

    @Test
    fun showsEmptyTrashMessageWhenNoItems() {
        composeRule.setContent {
            ScanAppTheme {
                TrashContent(
                    uiState = TrashUiState(documents = emptyList()),
                    selectedNavIndex = 3,
                    onNavItemSelected = {},
                )
            }
        }

        composeRule.onNodeWithText("Trash is empty").assertIsDisplayed()
    }

    @Test
    fun clickingRestoreItemTriggersCallback() {
        var restoredItem: TrashItemUiModel? = null

        composeRule.setContent {
            ScanAppTheme {
                TrashContent(
                    uiState = TrashUiState(documents = sampleItems),
                    selectedNavIndex = 3,
                    onNavItemSelected = {},
                    onRestoreClick = { restoredItem = it },
                )
            }
        }

        composeRule.onNodeWithText("Restore").performClick()
        assertEquals(1L, restoredItem?.id)
    }

    @Test
    fun clickingDeleteItemTriggersCallback() {
        var deletedItem: TrashItemUiModel? = null

        composeRule.setContent {
            ScanAppTheme {
                TrashContent(
                    uiState = TrashUiState(documents = sampleItems),
                    selectedNavIndex = 3,
                    onNavItemSelected = {},
                    onDeletePermanentlyClick = { deletedItem = it },
                )
            }
        }

        composeRule.onNodeWithText("Delete").performClick()
        assertEquals(1L, deletedItem?.id)
    }

    @Test
    fun showsMadeInIndiaFooter() {
        composeRule.setContent {
            ScanAppTheme {
                TrashContent(
                    uiState = TrashUiState(documents = sampleItems),
                    selectedNavIndex = 3,
                    onNavItemSelected = {},
                )
            }
        }

        composeRule.onNodeWithText("Proudly Made in India").assertIsDisplayed()
    }
}
