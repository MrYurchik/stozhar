package ua.stozhar.feature.packs

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.stozhar.core.download.PackUpdateInfo
import ua.stozhar.core.download.PackUpdateStatus

class PackUpdateResolverTest {
    @Test
    fun `resolveForDownload refreshes cached failed snapshot`() =
        runBlocking {
            val failedCached =
                PackUpdateInfo(
                    packId = "map-ukraine",
                    sourceId = "mapsforge-map-ukraine",
                    status = PackUpdateStatus.FAILED,
                    errorCode = "no_network",
                )
            val remote = completeUpdate(PackUpdateStatus.UP_TO_DATE, version = "v2")
            var remoteCalled = false

            val resolved =
                PackUpdateResolver.resolveForDownload(
                    cached = failedCached,
                    fetchRemote = {
                        remoteCalled = true
                        remote
                    },
                )

            assertTrue(remoteCalled)
            assertEquals(remote, resolved)
        }

    @Test
    fun `resolveForDownload refreshes incomplete cached snapshot`() =
        runBlocking {
            val incompleteCached =
                PackUpdateInfo(
                    packId = "map-ukraine",
                    sourceId = "mapsforge-map-ukraine",
                    status = PackUpdateStatus.UP_TO_DATE,
                    availableVersionValue = "v1",
                    resolvedUrl = null,
                    resolvedFileName = null,
                )
            val remote = completeUpdate(PackUpdateStatus.UP_TO_DATE, version = "v2")
            var remoteCalled = false

            val resolved =
                PackUpdateResolver.resolveForDownload(
                    cached = incompleteCached,
                    fetchRemote = {
                        remoteCalled = true
                        remote
                    },
                )

            assertTrue(remoteCalled)
            assertEquals(remote, resolved)
        }

    @Test
    fun `resolveForDownload reuses complete non-failed cached snapshot`() =
        runBlocking {
            val cached = completeUpdate(PackUpdateStatus.UP_TO_DATE, version = "v1")
            var remoteCalled = false

            val resolved =
                PackUpdateResolver.resolveForDownload(
                    cached = cached,
                    fetchRemote = {
                        remoteCalled = true
                        null
                    },
                )

            assertTrue(!remoteCalled)
            assertEquals(cached, resolved)
        }

    @Test
    fun `resolveForUpdate ignores cached up-to-date snapshot and checks remote`() =
        runBlocking {
            val cached = completeUpdate(PackUpdateStatus.UP_TO_DATE, version = "v1")
            val remote = completeUpdate(PackUpdateStatus.UPDATE_AVAILABLE, version = "v2")
            var remoteCalled = false

            val resolved =
                PackUpdateResolver.resolveForUpdate(
                    cached = cached,
                    fetchRemote = {
                        remoteCalled = true
                        remote
                    },
                )

            assertTrue(remoteCalled)
            assertEquals(remote, resolved)
        }

    @Test
    fun `resolveForUpdate returns null when remote has no update available`() =
        runBlocking {
            val cached = completeUpdate(PackUpdateStatus.UP_TO_DATE, version = "v1")
            val remote = completeUpdate(PackUpdateStatus.UP_TO_DATE, version = "v1")

            val resolved =
                PackUpdateResolver.resolveForUpdate(
                    cached = cached,
                    fetchRemote = { remote },
                )

            assertNull(resolved)
        }

    @Test
    fun `resolveForUpdate reuses cached snapshot when update is available and complete`() =
        runBlocking {
            val cached = completeUpdate(PackUpdateStatus.UPDATE_AVAILABLE, version = "v2")
            var remoteCalled = false

            val resolved =
                PackUpdateResolver.resolveForUpdate(
                    cached = cached,
                    fetchRemote = {
                        remoteCalled = true
                        null
                    },
                )

            assertTrue(!remoteCalled)
            assertEquals(cached, resolved)
        }

    private fun completeUpdate(
        status: PackUpdateStatus,
        version: String,
    ): PackUpdateInfo =
        PackUpdateInfo(
            packId = "map-ukraine",
            sourceId = "mapsforge-map-ukraine",
            status = status,
            availableVersionValue = version,
            resolvedUrl = "https://example.org/ukraine.map",
            resolvedFileName = "ukraine.map",
        )
}
