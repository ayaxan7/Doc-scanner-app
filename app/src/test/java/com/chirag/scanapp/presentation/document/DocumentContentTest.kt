package com.chirag.scanapp.presentation.document

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import com.chirag.scanapp.core.ui.UiText
import com.chirag.scanapp.presentation.theme.ScanAppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DocumentContentTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun analysedState() = DocumentUiState(
        documentId = 1L,
        isAnalysing = false,
        title = "October Invoice",
        pagePaths = listOf("/tmp/page-1.jpg"),
        summary = "An invoice from Acme for October.",
        keyPoints = listOf("Total 120", "Due 31 Oct", "VAT included"),
        hashtags = listOf("invoice", "billing"),
    )

    @Test
    fun analysingShowsAProgressMessage() {
        composeRule.setContent {
            ScanAppTheme {
                DocumentContent(
                    uiState = DocumentUiState(isAnalysing = true),
                    onBack = {},
                    onRetry = {},
                    onToolClick = {},
                    onDownload = {},
                    onShare = {},
                )
            }
        }

        composeRule.onNodeWithText("Reading your document…").assertIsDisplayed()
    }

    @Test
    fun theTopBarShowsTheAiTitle() {
        composeRule.setContent {
            ScanAppTheme {
                DocumentContent(
                    uiState = analysedState(),
                    onBack = {},
                    onRetry = {},
                    onToolClick = {},
                    onDownload = {},
                    onShare = {},
                )
            }
        }

        composeRule.onNodeWithText("October Invoice").assertIsDisplayed()
    }

    @Test
    fun tappingBackLeavesTheScreen() {
        var backCount = 0
        composeRule.setContent {
            ScanAppTheme {
                DocumentContent(
                    uiState = analysedState(),
                    onBack = { backCount++ },
                    onRetry = {},
                    onToolClick = {},
                    onDownload = {},
                    onShare = {},
                )
            }
        }

        composeRule.onNodeWithContentDescription("Back").performClick()

        assertEquals(1, backCount)
    }

    @Test
    fun theEditPageShowsTheToolbar() {
        composeRule.setContent {
            ScanAppTheme {
                DocumentContent(
                    uiState = analysedState(),
                    onBack = {},
                    onRetry = {},
                    onToolClick = {},
                    onDownload = {},
                    onShare = {},
                )
            }
        }

        composeRule.onNodeWithText("Edit document").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Add").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Crop").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Rotate").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Filter").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Add sign").assertIsDisplayed()
    }

    @Test
    fun tappingAToolReportsIt() {
        val tapped = mutableListOf<String>()
        composeRule.setContent {
            ScanAppTheme {
                DocumentContent(
                    uiState = analysedState(),
                    onBack = {},
                    onRetry = {},
                    onToolClick = { tapped += it },
                    onDownload = {},
                    onShare = {},
                )
            }
        }

        composeRule.onNodeWithContentDescription("Crop").performClick()

        assertEquals(listOf("crop"), tapped)
    }

    @Test
    fun theSummaryPageShowsSummaryKeyPointsAndHashtags() {
        composeRule.setContent {
            ScanAppTheme {
                DocumentContent(
                    uiState = analysedState(),
                    onBack = {},
                    onRetry = {},
                    onToolClick = {},
                    onDownload = {},
                    onShare = {},
                )
            }
        }

        composeRule.onNodeWithText("Summarize document").performClick()

        composeRule.onNodeWithText("Summary").assertIsDisplayed()
        composeRule.onNodeWithText("An invoice from Acme for October.").assertIsDisplayed()
        composeRule.onNodeWithText("Key points").assertIsDisplayed()
        composeRule.onNodeWithText("Total 120").assertIsDisplayed()
        composeRule.onNodeWithText("Due 31 Oct").assertIsDisplayed()
        // Hashtags sit below the fold in the scrollable summary column.
        composeRule.onNodeWithText("#invoice").assertExists()
        composeRule.onNodeWithText("#billing").assertExists()
    }

    @Test
    fun downloadAndShareAreShownOnTheSummaryPage() {
        var downloads = 0
        var shares = 0
        composeRule.setContent {
            ScanAppTheme {
                DocumentContent(
                    uiState = analysedState(),
                    onBack = {},
                    onRetry = {},
                    onToolClick = {},
                    onDownload = { downloads++ },
                    onShare = { shares++ },
                )
            }
        }

        composeRule.onNodeWithText("Summarize document").performClick()
        composeRule.onNodeWithText("Download").performClick()
        composeRule.onNodeWithText("Share").performClick()

        assertEquals(1, downloads)
        assertEquals(1, shares)
    }

    @Test
    fun aFailedAnalysisOffersARetry() {
        var retries = 0
        composeRule.setContent {
            ScanAppTheme {
                DocumentContent(
                    uiState = DocumentUiState(
                        isAnalysing = false,
                        title = "Doc",
                        analysisError = UiText.Literal("No internet connection"),
                    ),
                    onBack = {},
                    onRetry = { retries++ },
                    onToolClick = {},
                    onDownload = {},
                    onShare = {},
                )
            }
        }

        composeRule.onNodeWithText("No internet connection").assertIsDisplayed()
        composeRule.onNodeWithText("Try again").performClick()
        assertEquals(1, retries)
    }

    @Test
    fun anAnalysedSummaryShowsTheSummary() {
        composeRule.setContent {
            ScanAppTheme {
                DocumentContent(
                    uiState = analysedState(),
                    onBack = {},
                    onRetry = {},
                    onToolClick = {},
                    onDownload = {},
                    onShare = {},
                )
            }
        }

        composeRule.onNodeWithText("Summarize document").performClick()

        composeRule.onNodeWithText("An invoice from Acme for October.").assertIsDisplayed()
    }

    @Test
    fun thePagerSwipesToTheSummary() {
        composeRule.setContent {
            ScanAppTheme {
                DocumentContent(
                    uiState = analysedState(),
                    onBack = {},
                    onRetry = {},
                    onToolClick = {},
                    onDownload = {},
                    onShare = {},
                )
            }
        }

        composeRule.onNodeWithText("Edit document").assertIsDisplayed()
        composeRule.onRoot().performTouchInput { swipeLeft() }

        composeRule.onNodeWithText("Summary").assertIsDisplayed()
    }
}
