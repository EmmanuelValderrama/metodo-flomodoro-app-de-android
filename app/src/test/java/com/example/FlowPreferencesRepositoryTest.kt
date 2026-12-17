package com.example

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.example.data.preferences.FlowPreferencesRepository
import com.example.domain.FlowConstants
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class FlowPreferencesRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun withRepo(
        fileName: String,
        block: suspend (FlowPreferencesRepository) -> Unit,
    ) = runBlocking {
        val dataStoreScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        try {
            val dataStore = PreferenceDataStoreFactory.create(
                scope = dataStoreScope,
                produceFile = { tempFolder.newFile(fileName) },
            )
            block(FlowPreferencesRepository(dataStore))
        } finally {
            dataStoreScope.cancel()
        }
    }

    @Test
    fun `initial defaults match FlowConstants and app expectations`() = withRepo("defaults.preferences_pb") { repo ->
        val initial = repo.preferences.first()

        assertEquals(FlowConstants.DEFAULT_BREAK_RATIO_DIVISOR, initial.breakRatioDivisor)
        assertEquals(120, initial.dailyGoalMinutes)
        assertTrue(initial.hapticOnBreakEnd)
        assertTrue(initial.soundOnBreakEnd)
        assertEquals("STUDY", initial.selectedCategory)
        assertEquals("General", initial.selectedSubTag)
        assertTrue(initial.customTags.isEmpty())
        assertTrue(initial.dismissedTags.isEmpty())
        assertFalse(initial.skipSignIn)
    }

    @Test
    fun `break ratio and daily goal clamp out-of-range inputs`() = withRepo("clamping.preferences_pb") { repo ->
        repo.setBreakRatioDivisor(1)
        assertEquals(FlowConstants.MIN_BREAK_RATIO_DIVISOR, repo.preferences.first().breakRatioDivisor)
        repo.setBreakRatioDivisor(99)
        assertEquals(FlowConstants.MAX_BREAK_RATIO_DIVISOR, repo.preferences.first().breakRatioDivisor)

        repo.setDailyGoalMinutes(5)
        assertEquals(30, repo.preferences.first().dailyGoalMinutes)
        repo.setDailyGoalMinutes(1200)
        assertEquals(600, repo.preferences.first().dailyGoalMinutes)
    }

    @Test
    fun `addCustomTag and removeCustomTag handle deduplication sorting dismissedTags and fallback`() = withRepo("tags.preferences_pb") { repo ->
        repo.addCustomTag("  Backend  ")
        repo.addCustomTag("Algebra")
        // Duplicate with different casing keeps original casing and selects it
        repo.addCustomTag("algebra")

        val afterAdd = repo.preferences.first()
        assertEquals(listOf("Algebra", "Backend"), afterAdd.customTags)
        assertEquals("Algebra", afterAdd.selectedSubTag)

        // Removing currently selected tag resets subTag to General and records lowercase in dismissedTags
        repo.removeCustomTag("algebra")
        val afterRemove = repo.preferences.first()
        assertEquals(listOf("Backend"), afterRemove.customTags)
        assertTrue(afterRemove.dismissedTags.contains("algebra"))
        assertEquals("General", afterRemove.selectedSubTag)

        // Re-adding a dismissed tag clears it from dismissedTags
        repo.addCustomTag("Algebra")
        val afterReAdd = repo.preferences.first()
        assertFalse(afterReAdd.dismissedTags.contains("algebra"))
        assertEquals("Algebra", afterReAdd.selectedSubTag)
    }

    @Test
    fun `category audio haptic and sign-in skip toggles persist`() = withRepo("toggles.preferences_pb") { repo ->
        repo.setSelectedCategory("WORK", "Código")
        repo.setHapticOnBreakEnd(false)
        repo.setSoundOnBreakEnd(false)
        repo.setSkipSignIn(true)

        val prefs = repo.preferences.first()
        assertEquals("WORK", prefs.selectedCategory)
        assertEquals("Código", prefs.selectedSubTag)
        assertFalse(prefs.hapticOnBreakEnd)
        assertFalse(prefs.soundOnBreakEnd)
        assertTrue(prefs.skipSignIn)

        repo.setSelectedSubTag("Diseño")
        assertEquals("Diseño", repo.preferences.first().selectedSubTag)
    }

    @Test
    fun `timerAnimation defaults to AUTO and persists explicit choices from 10 styles`() = withRepo("anim.preferences_pb") { repo ->
        assertEquals(com.example.domain.FlowLoopAnimation.AUTO_ID, repo.preferences.first().timerAnimation)
        assertEquals(10, com.example.domain.FlowLoopAnimation.entries.size)

        repo.setTimerAnimation(com.example.domain.FlowLoopAnimation.DNA_HELIX.id)
        assertEquals("DNA_HELIX", repo.preferences.first().timerAnimation)

        repo.setTimerAnimation("unknown_style")
        assertEquals(com.example.domain.FlowLoopAnimation.AUTO_ID, repo.preferences.first().timerAnimation)

        assertEquals(
            com.example.domain.FlowLoopAnimation.BREATHING_AURORA,
            com.example.domain.FlowLoopAnimation.resolve(
                selectedId = com.example.domain.FlowLoopAnimation.AUTO_ID,
                isBreak = true,
                category = com.example.domain.FlowCategory.STUDY,
                subTag = "General",
            ),
        )
        assertEquals(
            com.example.domain.FlowLoopAnimation.EQUALIZER_PULSE,
            com.example.domain.FlowLoopAnimation.resolve(
                selectedId = com.example.domain.FlowLoopAnimation.AUTO_ID,
                isBreak = false,
                category = com.example.domain.FlowCategory.WORK,
                subTag = "Código",
            ),
        )
    }

    @Test
    fun `location memory persists custom locations lastLocation and removals`() = withRepo("locations.preferences_pb") { repo ->
        assertEquals("", repo.preferences.first().lastLocation)
        assertTrue(repo.preferences.first().savedLocations.isEmpty())

        repo.addSavedLocation("  Coworking Norte  ")
        repo.addSavedLocation("coworking norte")

        val afterAdd = repo.preferences.first()
        assertEquals(listOf("Coworking Norte"), afterAdd.savedLocations)
        assertEquals("Coworking Norte", afterAdd.lastLocation)

        repo.setLastLocation("Biblioteca")
        val afterPreset = repo.preferences.first()
        assertEquals("Biblioteca", afterPreset.lastLocation)
        // Preset locations don't duplicate into custom savedLocations
        assertEquals(listOf("Coworking Norte"), afterPreset.savedLocations)

        repo.removeSavedLocation("Coworking Norte")
        val afterRemove = repo.preferences.first()
        assertTrue(afterRemove.savedLocations.isEmpty())
        assertTrue(afterRemove.dismissedLocations.contains("coworking norte"))
    }
}
