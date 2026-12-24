package ua.stozhar.feature.packs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OnboardingMessagePlacementTest {
    @Test
    fun `start button feedback is placed next to the footer actions`() {
        assertEquals(OnboardingMessagePlacement.Footer, OnboardingMessage.Offline.placement)
        assertEquals(OnboardingMessagePlacement.Footer, OnboardingMessage.StartFailed.placement)
        assertEquals(
            OnboardingMessagePlacement.Footer,
            OnboardingMessage.StartPartialFailure(startedCount = 1, failedCount = 1, offlineCount = 0).placement,
        )
    }

    @Test
    fun `no storage message stays under the header`() {
        assertEquals(OnboardingMessagePlacement.TopBanner, OnboardingMessage.NoStorageAvailable.placement)
    }

    @Test
    fun `footer item index is null when footer is not rendered`() {
        assertNull(onboardingFooterItemIndex(OnboardingUiState(isLoading = true)))
        assertNull(onboardingFooterItemIndex(OnboardingUiState(isLoading = false, loadFailed = true)))
        assertNull(onboardingFooterItemIndex(OnboardingUiState(isLoading = false, bundles = emptyList())))
    }

    @Test
    fun `footer item index follows emitted item order`() {
        val bundles = sampleBundles()

        val plain =
            OnboardingUiState(
                isLoading = false,
                bundles = bundles,
                selectedBundleId = OnboardingBundleId.RECOMMENDED,
            )
        // header(0), subtitle(1), device_storage(2), three bundles(3..5), actions(6)
        assertEquals(6, onboardingFooterItemIndex(plain))

        val topMessage =
            plain.copy(
                isOffline = true,
                message = OnboardingMessage.NoStorageAvailable,
            )
        // header(0), subtitle(1), offline_banner(2), message_banner(3),
        // device_storage(4), three bundles(5..7), actions(8)
        assertEquals(8, onboardingFooterItemIndex(topMessage))

        val footerMessage =
            plain.copy(
                isOffline = true,
                message = OnboardingMessage.Offline,
            )
        // header(0), subtitle(1), offline_banner(2), device_storage(3),
        // three bundles(4..6), actions(7) — the footer message lives inside actions
        assertEquals(7, onboardingFooterItemIndex(footerMessage))
    }

    private fun sampleBundles(): List<OnboardingBundleUiModel> =
        OnboardingBundleId.entries.map { id ->
            OnboardingBundleUiModel(
                id = id,
                packIds = emptyList(),
                downloadablePackIds = emptyList(),
                totalKnownBytes = 0L,
                remainingDownloadBytes = 0L,
                requiredStorageBytes = 0L,
                unknownSizeCount = 0,
                missingPackIds = emptyList(),
                fitsStorage = true,
                shortfallBytes = 0L,
                allInstalled = false,
            )
        }
}
