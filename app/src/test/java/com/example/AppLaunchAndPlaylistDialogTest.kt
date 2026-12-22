package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppLaunchAndPlaylistDialogTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `app launches into receiver osd and add playlist dialog opens without crash`() {
        val activity = composeRule.activity
        composeRule.waitForIdle()

        // Verify primary CTA on receiver empty screen opens Playlists -> Add Playlist dialog
        composeRule.onNodeWithTag("home_primary_cta").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("playlist_name_input").assertIsDisplayed()
        composeRule.onNodeWithTag("playlist_url_input").assertIsDisplayed()

        // Switch tabs inside dialog (Kurdish File, Xtream, MAC)
        composeRule.onNodeWithText(activity.getString(R.string.playlist_tab_file)).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Xtream").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("MAC").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("mac_portal_url_input").assertIsDisplayed()
        composeRule.onNodeWithTag("mac_address_input").assertIsDisplayed()
        composeRule.onNodeWithTag("playlist_save_btn").assertIsDisplayed()
    }

    @Test
    fun `receiver topbar menu and remote buttons navigate without crash`() {
        val activity = composeRule.activity
        composeRule.waitForIdle()

        // Open Menu hub from receiver topbar
        composeRule.onNodeWithTag("topbar_menu_btn").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        // Scroll to and open Settings from Menu hub
        composeRule.onNodeWithTag("home_screen_list").performScrollToNode(hasTestTag("qa_settings"))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("qa_settings").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        val amiriLabel = activity.getString(R.string.settings_font_amiri)
        composeRule.onNodeWithTag("settings_screen").performScrollToNode(hasText(amiriLabel))
        composeRule.onNodeWithText(amiriLabel).assertExists()

        val receiverThemeLabel = activity.getString(R.string.settings_theme_receiver)
        composeRule.onNodeWithTag("settings_screen").performScrollToNode(hasText(receiverThemeLabel))
        composeRule.onNodeWithText(receiverThemeLabel).assertExists()
    }
}
