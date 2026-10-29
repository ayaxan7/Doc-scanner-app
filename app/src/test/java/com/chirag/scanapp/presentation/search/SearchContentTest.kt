package com.chirag.scanapp.presentation.search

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
                    selectedNavIndex = 1,
                    onNavItemSelected = {},
                )
            }
        }

        composeRule.onNodeWithText("Search by name").assertIsDisplayed()
    }

    @Test
    fun showsAHintBeforeTheFirstSearch() {
        composeRule.setContent {
            ScanAppTheme {
                SearchContent(
                    uiState = SearchUiState(),
                    onQueryChange = {},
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
                    selectedNavIndex = 1,
                    onNavItemSelected = { selected = it },
                )
            }
        }

        composeRule.onNodeWithContentDescription("Folders").performClick()

        assertEquals(2, selected)
    }
}
