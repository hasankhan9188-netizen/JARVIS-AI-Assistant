package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.jarvis.data.GeneratedReelBlueprint
import com.example.jarvis.data.LocalJarvisRepository
import com.example.jarvis.data.ReelLanguage
import com.example.jarvis.data.ReelStyle
import com.example.jarvis.data.SettingsRepository
import com.example.jarvis.data.TaskCategory
import com.example.jarvis.data.TaskPriority
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
class JarvisGuestModeTest {

    @get:Rule
    val composeTestRule = createEmptyComposeRule()

    @Test
    fun `clicking Start JARVIS opens home screen immediately without sign in`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val settingsRepo = SettingsRepository(context)
        settingsRepo.setGuestModeStarted(false)

        ActivityScenario.launch(MainActivity::class.java).use {
            composeTestRule.waitForIdle()

            // Welcome screen shows Start JARVIS and NO Sign In / Sign Up buttons
            composeTestRule.onNodeWithTag("start_jarvis_button").performScrollTo().assertIsDisplayed()
            composeTestRule.onNodeWithText("Start JARVIS").assertIsDisplayed()
            composeTestRule.onNodeWithText("Sign in with Google").assertDoesNotExist()
            composeTestRule.onNodeWithTag("google_sign_in_button").assertDoesNotExist()

            // Click Start JARVIS
            composeTestRule.onNodeWithTag("start_jarvis_button").performClick()
            composeTestRule.waitForIdle()

            assertTrue(settingsRepo.isGuestModeStarted())

            // App opens directly into the JARVIS home screen
            composeTestRule.onNodeWithTag("jarvis_arc_core").assertIsDisplayed()
            composeTestRule.onNodeWithTag("command_input_field").assertIsDisplayed()
            composeTestRule.onNodeWithTag("mic_button").assertIsDisplayed()
            composeTestRule.onNodeWithTag("nav_core").assertIsDisplayed()
            composeTestRule.onNodeWithTag("nav_tasks").assertIsDisplayed()
            composeTestRule.onNodeWithTag("nav_studio").assertIsDisplayed()
            composeTestRule.onNodeWithTag("nav_tools").assertIsDisplayed()

            // Verify Tools tab shows Private Local Mode instead of Sign Out / Google account prompt
            composeTestRule.onNodeWithTag("nav_tools").performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNode(hasScrollToNodeAction())
                .performScrollToNode(hasText("Private Local Mode"))
            composeTestRule.onNodeWithText("Private Local Mode").assertIsDisplayed()
            composeTestRule.onNodeWithTag("sign_out_button").assertDoesNotExist()

            // Verify returning to welcome screen resets guest mode flag and shows Start JARVIS
            composeTestRule.onNodeWithTag("return_welcome_button").performClick()
            composeTestRule.waitForIdle()
            assertFalse(settingsRepo.isGuestModeStarted())
            composeTestRule.onNodeWithTag("start_jarvis_button").performScrollTo().assertIsDisplayed()
        }
    }

    @Test
    fun `relaunching after Start JARVIS opens directly into home screen`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        SettingsRepository(context).setGuestModeStarted(true)

        ActivityScenario.launch(MainActivity::class.java).use {
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("start_jarvis_button").assertDoesNotExist()
            composeTestRule.onNodeWithTag("jarvis_arc_core").assertIsDisplayed()
            composeTestRule.onNodeWithTag("nav_core").assertIsDisplayed()
        }
    }

    @Test
    fun `local guest repository persists messages tasks and reels across instances`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo1 = LocalJarvisRepository(context)

        val msgRes = repo1.addMessage(
            role = "user",
            text = "Namaste Jarvis",
            language = "mixed"
        )
        assertTrue(msgRes.isSuccess)

        val taskRes = repo1.addTask(
            title = "Test Reminder",
            notes = "Check voice output",
            category = TaskCategory.REMINDER,
            priority = TaskPriority.HIGH,
            dueTimeText = "In 15m",
            dueEpochMs = System.currentTimeMillis() + 900_000L
        )
        val taskId = taskRes.getOrThrow()
        repo1.toggleTaskCompleted(taskId, true)

        val reelRes = repo1.saveReel(
            GeneratedReelBlueprint(
                title = "AI Future Reel",
                topic = "AI in 2026",
                language = ReelLanguage.HINDI,
                style = ReelStyle.STORYTELLING,
                durationSeconds = 45,
                hook = "Kya AI aapki life badal dega?",
                script = "Namaskar dosto!",
                voiceoverPrompt = "Calm male Hindi tone",
                videoPrompt = "Vertical 9:16 glowing cyan studio",
                caption = "Save this!",
                hashtags = listOf("AI", "#HindiTech"),
                scenes = listOf("0-3s: Intro hook")
            )
        )
        val reelId = reelRes.getOrThrow()

        // Create a fresh repository instance to verify persistence on disk
        val repo2 = LocalJarvisRepository(context)
        val messages = repo2.observeMessages(50L).first()
        assertTrue(messages.any { it.text == "Namaste Jarvis" })

        val tasks = repo2.observeTasks().first()
        val savedTask = tasks.first { it.id == taskId }
        assertTrue(savedTask.completed)
        assertEquals("Test Reminder", savedTask.title)

        val reels = repo2.observeReels().first()
        val savedReel = reels.first { it.id == reelId }
        assertEquals("9:16", savedReel.aspectRatio)
        assertEquals(listOf("#AI", "#HindiTech"), savedReel.hashtags)

        // Cleanup mutations
        repo2.deleteTask(taskId)
        repo2.deleteReel(reelId)
        repo2.clearMessages()

        assertFalse(repo2.observeTasks().first().any { it.id == taskId })
        assertFalse(repo2.observeReels().first().any { it.id == reelId })
        assertTrue(repo2.observeMessages(50L).first().isEmpty())
    }
}
