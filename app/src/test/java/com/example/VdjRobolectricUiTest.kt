package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.data.BuiltInMappings
import com.example.data.MappingJsonSerializer
import com.example.data.SettingsRepository
import com.example.data.VdjDatabaseHelper
import com.example.library.LibraryRepository
import com.example.model.LibrarySortMode
import com.example.model.LibraryTrack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VdjRobolectricUiTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `mapping serializer round trip and validation work`() {
        val json = MappingJsonSerializer.toJson(BuiltInMappings.pioneerDdj400)
        val decoded = MappingJsonSerializer.fromJson(json).getOrThrow()
        assertEquals(BuiltInMappings.pioneerDdj400.entries.size, decoded.entries.size)
        assertTrue(MappingJsonSerializer.fromJson("{}").isFailure)
    }

    @Test
    fun `sqlite database and library sorting work offline`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = VdjDatabaseHelper(context)
        val mappings = db.getAllMappings()
        assertTrue(mappings.size >= 4)

        val repo = LibraryRepository(db)
        val sample = listOf(
            LibraryTrack("1", "Alpha", "DJ One", 128.0, "8A", 9, 240, "House", "/music/a.mp3"),
            LibraryTrack("2", "Beta", "DJ Two", 124.0, "4A", 6, 210, "Deep", "/music/b.mp3")
        )
        repo.cacheTracks(sample)
        val sortedByBpm = repo.filterAndSort(repo.getCachedTracks(), "", "All Crates", LibrarySortMode.BPM)
        assertEquals("Beta", sortedByBpm.first().title)

        val settingsRepo = SettingsRepository(context)
        val updated = settingsRepo.load().copy(leftHandedLayout = true, nightMode = true)
        settingsRepo.save(updated)
        assertTrue(settingsRepo.load().leftHandedLayout)
        assertTrue(settingsRepo.load().nightMode)
        db.close()
    }

    @Test
    fun `ui displays top status bar and opens connection sampler video and settings overlays`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Marquez DJ Pro", context.getString(R.string.app_name))

        composeRule.waitForIdle()
        if (composeRule.onAllNodesWithTag("auth_cancel_btn").fetchSemanticsNodes().isNotEmpty()) {
            composeRule.onNodeWithTag("auth_cancel_btn").performClick()
            composeRule.waitForIdle()
        }

        composeRule.onNodeWithTag("startup_intro_skip_btn").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("legal_acknowledgement_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("legal_check_all_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("legal_acknowledge_accept_btn").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("top_connection_btn").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("conn_host_input").assertIsDisplayed()
        composeRule.onNodeWithTag("conn_close_btn").performClick()

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("top_credits_btn").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("credits_showcase_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("credits_close_btn").performClick()

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("top_laws_btn").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("legal_acknowledgement_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("legal_close_btn").performClick()

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("top_sampler_btn").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("user_sampler_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("sampler_add_next_sfx_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("sampler_close_btn").performClick()

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("top_genius_btn").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("genius_studio_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("genius_tab_harmonic").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("genius_tab_gate_mic").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("genius_close_btn").performClick()

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("top_feedback_btn").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("beta_feedback_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("feedback_close_btn").performClick()

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("top_video_btn").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("video_mix_studio_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("video_studio_close_btn").performClick()

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("top_settings_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_left_handed_switch").performScrollTo().assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("settings_close_btn").performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun `session state repository saves and restores booth state for home return`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = com.example.data.SessionStateRepository(context)
        val session = com.example.data.SavedBoothSession(
            deckA = com.example.model.DeckState(
                deckId = com.example.model.DeckId.A,
                title = "Club Anthem",
                artist = "DJ Marquez",
                bpm = 128.0,
                musicalKey = "8A",
                pitchPercent = 2.5f,
                elapsedSeconds = 42.5,
                totalSeconds = 210.0,
                isVideo = true,
                mediaUri = "content://media/video/12"
            ),
            deckB = com.example.model.DeckState(
                deckId = com.example.model.DeckId.B,
                title = "Midnight Groove",
                artist = "Guest",
                bpm = 126.0,
                musicalKey = "8B"
            ),
            mixer = com.example.model.MixerState(
                crossfader = 0.25f,
                masterVolume = 0.9f,
                effectActive = true,
                selectedEffect = com.example.model.EffectType.REVERB
            ),
            setTimerSeconds = 360L,
            isSetTimerRunning = true,
            savedAtMillis = 1700000000000L
        )
        repo.save(session, synchronous = true)
        val restored = repo.load()
        assertEquals("Club Anthem", restored?.deckA?.title)
        assertEquals(42.5, restored?.deckA?.elapsedSeconds ?: 0.0, 0.01)
        assertEquals("content://media/video/12", restored?.deckA?.mediaUri)
        assertTrue(restored?.deckA?.isVideo == true)
        assertEquals(0.25f, restored?.mixer?.crossfader ?: 0f, 0.001f)
        assertEquals(com.example.model.EffectType.REVERB, restored?.mixer?.selectedEffect)
        assertEquals(360L, restored?.setTimerSeconds)
    }
}
