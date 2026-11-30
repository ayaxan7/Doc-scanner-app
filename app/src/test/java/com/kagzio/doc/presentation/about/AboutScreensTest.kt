package com.kagzio.doc.presentation.about

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.kagzio.doc.presentation.theme.ScanAppTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AboutScreensTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun scrollToText(text: String) {
        composeRule
            .onAllNodes(hasScrollAction())
            .onFirst()
            .performScrollToNode(hasText(text, substring = true))
    }

    @Test
    fun aboutAppScreen_displaysAllCoreElements() {
        var thirdPartyClicked = false

        composeRule.setContent {
            ScanAppTheme {
                AboutAppScreen(
                    selectedNavIndex = 3,
                    onNavItemSelected = {},
                    appVersion = "1.1",
                    onThirdPartyLicenses = { thirdPartyClicked = true },
                )
            }
        }

        composeRule.onNodeWithText("About App").assertIsDisplayed()
        composeRule.onNodeWithText("Version 1.1").assertIsDisplayed()
        composeRule.onNodeWithText("Rate the App").assertIsDisplayed()
        composeRule.onNodeWithText("If you enjoy using Kagzio, please rate us and share your feedback. It helps us improve!").assertIsDisplayed()
        composeRule.onNodeWithText("Terms and conditions").assertIsDisplayed()
        composeRule.onNodeWithText("Third-Party Licenses").assertIsDisplayed()
        composeRule.onNodeWithText("Privacy Policy").assertIsDisplayed()

        scrollToText("© 2026 Kagzio. All rights reserved.")
        composeRule.onNodeWithText("© 2026 Kagzio. All rights reserved.").assertIsDisplayed()

        scrollToText("Invite & Share")
        composeRule.onNodeWithText("Invite & Share").assertIsDisplayed()

        scrollToText("Proudly Made in India")
        composeRule.onNodeWithText("Proudly Made in India").assertIsDisplayed()

        scrollToText("Third-Party Licenses")
        composeRule.onNodeWithText("Third-Party Licenses").performClick()
        assertTrue(thirdPartyClicked)
    }

    @Test
    fun thirdPartyLicensesScreen_displaysAllCategoriesAndDisclaimer() {
        composeRule.setContent {
            ScanAppTheme {
                ThirdPartyLicensesScreen(
                    selectedNavIndex = 3,
                    onNavItemSelected = {},
                )
            }
        }

        composeRule.onNodeWithText("Third-Party Licenses").assertIsDisplayed()
        composeRule.onNodeWithText("Cogzio uses third-party libraries, tools, and services to deliver core features such as scanning, OCR, AI processing, storage, and analytics. We acknowledge and thank the creators of these technologies.").assertIsDisplayed()

        scrollToText("• Tesseract OCR")
        composeRule.onNodeWithText("• Tesseract OCR").assertIsDisplayed()

        scrollToText("• Firebase (Authentication, Storage, Database)")
        composeRule.onNodeWithText("• Firebase (Authentication, Storage, Database)").assertIsDisplayed()

        scrollToText("• OpenAI API")
        composeRule.onNodeWithText("• OpenAI API").assertIsDisplayed()

        scrollToText("• Meilisearch / Elasticsearch")
        composeRule.onNodeWithText("• Meilisearch / Elasticsearch").assertIsDisplayed()

        scrollToText("All third-party libraries")
        composeRule.onNodeWithText("All third-party libraries", substring = true).assertIsDisplayed()

        scrollToText("Proudly Made in India")
        composeRule.onNodeWithText("Proudly Made in India").assertIsDisplayed()
    }

    @Test
    fun aboutAppScreen_doesNotShowBottomBarOrFloatingActionButtons() {
        composeRule.setContent {
            ScanAppTheme {
                AboutAppScreen(
                    onBack = {},
                    appVersion = "1.0.0",
                )
            }
        }

        composeRule.onNodeWithText("Home").assertDoesNotExist()
        composeRule.onNodeWithText("Profile").assertDoesNotExist()
    }

    @Test
    fun thirdPartyLicensesScreen_doesNotShowBottomBarOrFloatingActionButtons() {
        composeRule.setContent {
            ScanAppTheme {
                ThirdPartyLicensesScreen(
                    onBack = {},
                )
            }
        }

        composeRule.onNodeWithText("Home").assertDoesNotExist()
        composeRule.onNodeWithText("Profile").assertDoesNotExist()
    }
}
