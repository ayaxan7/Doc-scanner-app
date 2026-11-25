package com.kagzio.doc.presentation.search

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.kagzio.doc.domain.repository.RecentSearch
import com.kagzio.doc.presentation.home.model.DocumentUiModel
import com.kagzio.doc.presentation.theme.ScanAppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SearchContentTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun document(title: String) = DocumentUiModel(
        id = title,
        title = title,
        date = "14 Oct 2026, 10:30 AM",
        size = "1.0 MB",
        tag = "1 page",
        tagColor = androidx.compose.ui.graphics.Color.Blue,
        tagBg = androidx.compose.ui.graphics.Color.Cyan,
    )

    @Test
    fun showsTheSearchField() {
        composeRule.setContent {
            ScanAppTheme {
                SearchContent(
                    uiState = SearchUiState(),
                    onQueryChange = {},
                    onBack = {},
                    selectedNavIndex = 1,
                    onNavItemSelected = {},
                )
            }
        }

        composeRule.onNodeWithText("Search For").assertIsDisplayed()
    }

    @Test
    fun showsRecentSearchesWhenAvailable() {
        var clickedDocId = 0L
        var cleared = false
        composeRule.setContent {
            ScanAppTheme {
                SearchContent(
                    uiState = SearchUiState(
                        recentSearches = listOf(
                            RecentSearch(1L, "Electricity Bill", 1000L),
                            RecentSearch(2L, "Id scan", 2000L),
                        ),
                    ),
                    onQueryChange = {},
                    onBack = {},
                    selectedNavIndex = 1,
                    onNavItemSelected = {},
                    onDocumentClick = { id, _ -> clickedDocId = id },
                    onClearAllRecent = { cleared = true },
                )
            }
        }

        composeRule.onNodeWithText("Recent").assertIsDisplayed()
        composeRule.onNodeWithText("Electricity Bill").assertIsDisplayed()
        composeRule.onNodeWithText("Id scan").assertIsDisplayed()

        composeRule.onNodeWithText("Electricity Bill").performClick()
        assertEquals(1L, clickedDocId)

        composeRule.onNodeWithText("Clear all").performClick()
        assertEquals(true, cleared)
    }

    @Test
    fun showsAHintBeforeTheFirstSearchWhenNoRecentSearches() {
        composeRule.setContent {
            ScanAppTheme {
                SearchContent(
                    uiState = SearchUiState(),
                    onQueryChange = {},
                    onBack = {},
                    selectedNavIndex = 1,
                    onNavItemSelected = {},
                )
            }
        }

        composeRule.onNodeWithText("Search your documents by name").assertIsDisplayed()
    }

    @Test
    fun showsTheResultsAfterASearch() {
        composeRule.setContent {
            ScanAppTheme {
                SearchContent(
                    uiState = SearchUiState(
                        query = "invoice",
                        results = listOf(document("October Invoice")),
                        hasSearched = true,
                    ),
                    onQueryChange = {},
                    onBack = {},
                    selectedNavIndex = 1,
                    onNavItemSelected = {},
                )
            }
        }

        composeRule.onNodeWithText("October Invoice").assertIsDisplayed()
        composeRule.onNodeWithText("1 page").assertIsDisplayed()
    }

    @Test
    fun showsAnEmptyStateWhenNothingMatches() {
        composeRule.setContent {
            ScanAppTheme {
                SearchContent(
                    uiState = SearchUiState(query = "passport", hasSearched = true),
                    onQueryChange = {},
                    onBack = {},
                    selectedNavIndex = 1,
                    onNavItemSelected = {},
                )
            }
        }

        composeRule
            .onNodeWithText("No documents match \"passport\"")
            .assertIsDisplayed()
    }

    @Test
    fun showsTheSearchingIndicatorWhileRunning() {
        composeRule.setContent {
            ScanAppTheme {
                SearchContent(
                    uiState = SearchUiState(query = "in", isSearching = true),
                    onQueryChange = {},
                    onBack = {},
                    selectedNavIndex = 1,
                    onNavItemSelected = {},
                )
            }
        }

        composeRule.onNodeWithText("Searching…").assertIsDisplayed()
    }

    @Test
    fun theClearButtonClearsTheQuery() {
        var query = "invoice"
        composeRule.setContent {
            ScanAppTheme {
                SearchContent(
                    uiState = SearchUiState(query = "invoice", hasSearched = true),
                    onQueryChange = { query = it },
                    onBack = {},
                    selectedNavIndex = 1,
                    onNavItemSelected = {},
                )
            }
        }

        composeRule.onNodeWithContentDescription("Clear search").performClick()

        assertEquals("", query)
    }

    @Test
    fun tappingAnotherTabReportsItsIndex() {
        var selected = -1
        composeRule.setContent {
            ScanAppTheme {
                SearchContent(
                    uiState = SearchUiState(),
                    onQueryChange = {},
                    onBack = {},
                    selectedNavIndex = 1,
                    onNavItemSelected = { selected = it },
                )
            }
        }

        composeRule.onNodeWithContentDescription("Folders").performClick()

        assertEquals(2, selected)
    }
}
