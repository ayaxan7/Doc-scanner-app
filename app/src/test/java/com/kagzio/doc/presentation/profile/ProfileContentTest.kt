package com.kagzio.doc.presentation.profile

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.kagzio.doc.presentation.theme.ScanAppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ProfileContentTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val loadedState = ProfileUiState(
        isAuthenticated = true,
        userName = "Rohan Gaikwad",
        userPhone = "+91 99999 99999",
        isPremium = true,
        documentCount = 15,
        pageCount = 24,
        storageBytes = 5_120L,
        appVersion = "1.1",
        isLoading = false,
    )

    private fun scrollToText(text: String) {
        composeRule
            .onAllNodes(hasScrollAction())
            .onFirst()
            .performScrollToNode(hasText(text))
    }

    @Test
    fun showsUserProfileDetails() {
        composeRule.setContent {
            ScanAppTheme {
                ProfileContent(
                    uiState = loadedState,
                    selectedNavIndex = 3,
                    onNavItemSelected = {},
                )
            }
        }

        composeRule.onNodeWithText("Rohan Gaikwad").assertIsDisplayed()
        composeRule.onNodeWithText("+91 99999 99999").assertIsDisplayed()
        composeRule.onNodeWithText("Premium Member").assertIsDisplayed()
    }

    @Test
    fun showsMyDocumentsCardWithDynamicCount() {
        composeRule.setContent {
            ScanAppTheme {
                ProfileContent(
                    uiState = loadedState,
                    selectedNavIndex = 3,
                    onNavItemSelected = {},
                )
            }
        }

        composeRule.onNodeWithText("My Document").assertIsDisplayed()
        composeRule.onNodeWithText("15 Scan items").assertIsDisplayed()
    }

    @Test
    fun guestShowsSignInWithoutAvatarOrInventedDocuments() {
        var signInClicked = false
        composeRule.setContent {
            ScanAppTheme {
                ProfileContent(
                    uiState = ProfileUiState(documentCount = 0),
                    onSignIn = { signInClicked = true },
                    selectedNavIndex = 3,
                    onNavItemSelected = {},
                )
            }
        }

        composeRule.onNodeWithText("My Document").assertDoesNotExist()
        composeRule.onNodeWithText("Sign Out").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Edit Profile").assertDoesNotExist()
        composeRule.onNodeWithText("Sign In").assertIsDisplayed().performClick()
        assertTrue(signInClicked)
    }

    @Test
    fun showsAllMenuItems() {
        composeRule.setContent {
            ScanAppTheme {
                ProfileContent(
                    uiState = loadedState,
                    selectedNavIndex = 3,
                    onNavItemSelected = {},
                )
            }
        }

        scrollToText("About App")
        composeRule.onNodeWithText("About App").assertIsDisplayed()
        scrollToText("Settings")
        composeRule.onNodeWithText("Settings").assertIsDisplayed()
        scrollToText("Trash")
        composeRule.onNodeWithText("Trash").assertIsDisplayed()
        scrollToText("Subscription")
        composeRule.onNodeWithText("Subscription").assertIsDisplayed()
        scrollToText("Help & Support")
        composeRule.onNodeWithText("Help & Support").assertIsDisplayed()
        scrollToText("Share App")
        composeRule.onNodeWithText("Share App").assertIsDisplayed()
        scrollToText("Sign Out")
        composeRule.onNodeWithText("Sign Out").assertIsDisplayed()
    }

    @Test
    fun showsInviteAndShareBanner() {
        composeRule.setContent {
            ScanAppTheme {
                ProfileContent(
                    uiState = loadedState,
                    selectedNavIndex = 3,
                    onNavItemSelected = {},
                )
            }
        }

        scrollToText("Invite & Share")
        composeRule.onNodeWithText("Invite & Share").assertIsDisplayed()
        composeRule.onNodeWithText("Share it with your friends and simplify their document life").assertIsDisplayed()
        composeRule.onNodeWithText("Share Now").assertIsDisplayed()
    }

    @Test
    fun showsMadeInIndiaFooter() {
        composeRule.setContent {
            ScanAppTheme {
                ProfileContent(
                    uiState = loadedState,
                    selectedNavIndex = 3,
                    onNavItemSelected = {},
                )
            }
        }

        scrollToText("Proudly Made in India")
        composeRule.onNodeWithText("Proudly Made in India").assertIsDisplayed()
    }

    @Test
    fun tappingMenuItemsInvokesCallbacks() {
        var settingsClicked = false
        var trashClicked = false
        var signOutClicked = false

        composeRule.setContent {
            ScanAppTheme {
                ProfileContent(
                    uiState = loadedState,
                    selectedNavIndex = 3,
                    onNavItemSelected = {},
                    onSettings = { settingsClicked = true },
                    onTrash = { trashClicked = true },
                    onSignOut = { signOutClicked = true },
                )
            }
        }

        scrollToText("Settings")
        composeRule.onNodeWithText("Settings").performClick()
        assertTrue(settingsClicked)

        scrollToText("Trash")
        composeRule.onNodeWithText("Trash").performClick()
        assertTrue(trashClicked)

        scrollToText("Sign Out")
        composeRule.onNodeWithText("Sign Out").performClick()
        assertTrue(signOutClicked)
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
}
