package dev.diskvisualizer

import dev.diskvisualizer.update.AppVersion
import dev.diskvisualizer.update.Release
import dev.diskvisualizer.update.newestUpdate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdatesTest {
    private fun v(s: String) = AppVersion.parse(s)!!
    private fun rel(tag: String, pre: Boolean = tag.count { it == '.' } == 3) = Release(tag, "https://example/$tag", pre)

    @Test fun parsesReleaseAndPrereleaseTags() {
        assertEquals(AppVersion(1, 2, 3, null), v("v1.2.3"))
        assertEquals(AppVersion(0, 0, 2, 4), v("0.0.2.4"))
        assertTrue(v("0.0.0-dev").isPrerelease)
        assertNull(AppVersion.parse("nightly"))
        assertNull(AppVersion.parse("1.2"))
    }

    @Test fun releaseSortsAfterItsPrereleasesAndBeforeTheNextOnes() {
        assertTrue(v("0.0.2") > v("0.0.2.9"))
        assertTrue(v("0.0.3.1") > v("0.0.2"))
        assertTrue(v("0.0.10") > v("0.0.9"))
    }

    @Test fun stableInstallIgnoresPrereleases() {
        val releases = listOf(rel("v0.0.1"), rel("v0.0.2"), rel("v0.0.3.1"))
        assertEquals("v0.0.2", newestUpdate(v("0.0.1"), releases)?.first?.tag)
        assertNull(newestUpdate(v("0.0.2"), releases))
    }

    @Test fun prereleaseInstallSeesNewestOfEither() {
        val releases = listOf(rel("v0.0.2"), rel("v0.0.3.1"), rel("v0.0.3.2"), rel("v0.0.1"))
        assertEquals("v0.0.3.2", newestUpdate(v("0.0.2.5"), releases)?.first?.tag)
        // The stable release beats its own pre-releases.
        assertEquals("v0.0.2", newestUpdate(v("0.0.2.5"), listOf(rel("v0.0.2"), rel("v0.0.2.6")))?.first?.tag)
        assertEquals("v0.0.2", newestUpdate(v("0.0.0-dev"), listOf(rel("v0.0.2"), rel("v0.0.1")))?.first?.tag)
    }

    @Test fun ignoresTagsThatAreNotVersions() {
        assertNull(newestUpdate(v("0.0.1"), listOf(rel("latest", pre = false))))
    }
}
