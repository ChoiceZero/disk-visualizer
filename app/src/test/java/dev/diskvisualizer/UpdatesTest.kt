package dev.diskvisualizer

import dev.diskvisualizer.update.AppVersion
import dev.diskvisualizer.update.Release
import dev.diskvisualizer.update.includePrereleases
import dev.diskvisualizer.update.newestUpdate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

    @Test fun stableChannelIgnoresPrereleases() {
        val releases = listOf(rel("v0.0.1"), rel("v0.0.2"), rel("v0.0.3.1"))
        assertEquals("v0.0.2", newestUpdate(v("0.0.1"), releases, includePrereleases = false)?.first?.tag)
        assertNull(newestUpdate(v("0.0.2"), releases, includePrereleases = false))
        // A pre-release install on the stable channel waits for the next stable release.
        assertNull(newestUpdate(v("0.0.3.1"), releases + rel("v0.0.3.2"), includePrereleases = false))
        assertEquals("v0.0.3", newestUpdate(v("0.0.3.1"), releases + rel("v0.0.3"), includePrereleases = false)?.first?.tag)
    }

    @Test fun prereleaseChannelSeesNewestOfEither() {
        val releases = listOf(rel("v0.0.2"), rel("v0.0.3.1"), rel("v0.0.3.2"), rel("v0.0.1"))
        assertEquals("v0.0.3.2", newestUpdate(v("0.0.2.5"), releases, includePrereleases = true)?.first?.tag)
        // A stable install can opt in to pre-releases.
        assertEquals("v0.0.3.2", newestUpdate(v("0.0.2"), releases, includePrereleases = true)?.first?.tag)
        // The stable release beats its own pre-releases.
        assertEquals("v0.0.2", newestUpdate(v("0.0.2.5"), listOf(rel("v0.0.2"), rel("v0.0.2.6")), includePrereleases = true)?.first?.tag)
        assertEquals("v0.0.2", newestUpdate(v("0.0.0-dev"), listOf(rel("v0.0.2"), rel("v0.0.1")), includePrereleases = true)?.first?.tag)
    }

    @Test fun channelDefaultsToTheInstalledKind() {
        assertTrue(includePrereleases(choice = null, installed = "0.0.3.1"))
        assertTrue(includePrereleases(choice = null, installed = "0.0.0-dev"))
        assertFalse(includePrereleases(choice = null, installed = "0.0.3"))
        assertTrue(includePrereleases(choice = true, installed = "0.0.3"))
        assertFalse(includePrereleases(choice = false, installed = "0.0.3.1"))
    }

    @Test fun ignoresTagsThatAreNotVersions() {
        assertNull(newestUpdate(v("0.0.1"), listOf(rel("latest", pre = false)), includePrereleases = true))
    }
}
