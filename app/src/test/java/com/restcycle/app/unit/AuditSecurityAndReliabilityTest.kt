package com.restcycle.app.unit

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.restcycle.app.data.preferences.LatencyPreferencesRepository
import com.restcycle.app.domain.model.SleepHistoryCodec
import com.restcycle.app.domain.model.SleepQualityMood
import com.restcycle.app.domain.model.SleepSessionRecord
import com.restcycle.app.platform.audio.AmbientSoundMode
import com.restcycle.app.platform.audio.AmbientSoundPackManager
import com.restcycle.app.platform.audio.SoundMixCodec
import com.restcycle.app.platform.audio.SoundMixPreset
import com.restcycle.app.platform.update.GitHubUpdateChecker
import com.restcycle.app.platform.update.InstallLaunchResult
import com.restcycle.app.ui.viewmodel.SleepViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class AuditSecurityAndReliabilityTest {

    @Test
    fun updateUrlAllowlist_blocksCleartextAndNonGitHubHosts() {
        assertTrue(GitHubUpdateChecker.isAllowedDownloadUrl("https://github.com/kicsirigo/RestCycle/releases/download/v1.9.2/RestCycle-release.apk"))
        assertTrue(GitHubUpdateChecker.isAllowedDownloadUrl("https://objects.githubusercontent.com/github-production-release-asset/123"))
        assertTrue(GitHubUpdateChecker.isAllowedDownloadUrl("https://release-assets.githubusercontent.com/abc"))
        assertFalse(GitHubUpdateChecker.isAllowedDownloadUrl("http://github.com/kicsirigo/RestCycle/releases/download/v1.9.2/RestCycle-release.apk"))
        assertFalse(GitHubUpdateChecker.isAllowedDownloadUrl("https://evil.example.com/RestCycle-release.apk"))
        assertFalse(GitHubUpdateChecker.isAllowedDownloadUrl("https://github.com.evil.com/RestCycle-release.apk"))
        assertFalse(GitHubUpdateChecker.isAllowedDownloadUrl("http://127.0.0.1:8080/latest.apk"))
        assertTrue(GitHubUpdateChecker.isAllowedDownloadUrl("http://127.0.0.1:8080/latest.apk", allowLoopbackForTests = true))
    }

    @Test
    fun verifyDownloadedApk_rejectsTamperedOrInvalidApkAndCleansUp() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val fakeApk = File(context.cacheDir, "fake-update.apk").apply {
            writeText("not-a-real-signed-apk")
        }
        assertFalse(GitHubUpdateChecker.verifyDownloadedApk(context, fakeApk))
        assertEquals(InstallLaunchResult.FAILED, GitHubUpdateChecker.launchApkInstaller(context, fakeApk))
        assertFalse("Tampered APK should be deleted after verification failure", fakeApk.exists())
    }

    @Test
    fun flacMagicHeaderValidation_acceptsRealFlacHeaderAndRejectsGarbage() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val validFlac = File(context.cacheDir, "test_valid.flac").apply {
            writeBytes(byteArrayOf(0x66, 0x4C, 0x61, 0x43, 0x00, 0x00, 0x00, 0x22))
        }
        val invalidFile = File(context.cacheDir, "test_invalid.flac").apply {
            writeText("<html>404 Not Found</html>")
        }
        try {
            assertTrue(AmbientSoundPackManager.hasValidFlacHeader(validFlac))
            assertFalse(AmbientSoundPackManager.hasValidFlacHeader(invalidFile))
        } finally {
            validFlac.delete()
            invalidFile.delete()
        }
    }

    @Test
    fun miniJsonParser_rejectsDeeplyNestedJsonWithoutStackOverflow() {
        val depth = 200
        val deeplyNested = "{".repeat(depth) + "}".repeat(depth)
        assertNull(SleepHistoryCodec.importFromJson(deeplyNested))
    }

    @Test
    fun sleepViewModel_atomicCompleteSleepSession_andSanitizedUniqueSoundMix() = runTest {
        var atomicCallCount = 0
        val historyFlow = MutableStateFlow<List<SleepSessionRecord>>(emptyList())
        val activeStartFlow = MutableStateFlow(0L)
        val mixesFlow = MutableStateFlow<List<SoundMixPreset>>(emptyList())

        val repo = object : LatencyPreferencesRepository {
            override val sleepLatencyMinutes: Flow<Int> = MutableStateFlow(15)
            override val napLatencyMinutes: Flow<Int> = MutableStateFlow(10)
            override val activeSleepStartMillis: Flow<Long> = activeStartFlow
            override val sleepHistory: Flow<List<SleepSessionRecord>> = historyFlow
            override val savedSoundMixes: Flow<List<SoundMixPreset>> = mixesFlow

            override suspend fun setSleepLatency(minutes: Int) {}
            override suspend fun setNapLatency(minutes: Int) {}
            override suspend fun setActiveSleepStartMillis(epochMillis: Long) {
                activeStartFlow.value = epochMillis
            }
            override suspend fun setSleepHistory(records: List<SleepSessionRecord>) {
                historyFlow.value = records
            }
            override suspend fun completeSleepSession(records: List<SleepSessionRecord>) {
                atomicCallCount++
                activeStartFlow.value = 0L
                historyFlow.value = records
            }
            override suspend fun setSavedSoundMixes(presets: List<SoundMixPreset>) {
                mixesFlow.value = presets
            }
        }

        val vm = SleepViewModel(repository = repo)
        vm.startSleepSession(nowEpochMillis = 1_700_000_000_000L)
        vm.completeSleepSession(
            mood = SleepQualityMood.RESTED,
            nowEpochMillis = 1_700_000_000_000L + 465 * 60_000L
        )
        assertEquals(0L, vm.activeSleepStartMillis.value)
        assertEquals(1, vm.sleepHistory.value.size)

        // Delimiter-only mix name must sanitize cleanly to "Mix" and survive codec round-trip
        vm.saveSoundMix("~~~;;;", mapOf(AmbientSoundMode.STREAM_RAIN to 0.8f))
        vm.saveSoundMix("Rainy", mapOf(AmbientSoundMode.CAMPFIRE to 0.6f))
        val saved = vm.savedSoundMixes.value
        assertEquals(2, saved.size)
        assertEquals("Mix", saved[1].name)
        assertNotEquals(saved[0].id, saved[1].id)
        val encoded = SoundMixCodec.encode(saved)
        assertEquals(2, SoundMixCodec.decode(encoded).size)
    }
}
