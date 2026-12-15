package com.shelfscout.data.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckerTest {
    private fun release(tag: String, draft: Boolean = false, pre: Boolean = false, assets: String = """[{"name":"ShelfScout-$tag.apk","browser_download_url":"https://github.com/x/y/releases/download/$tag/ShelfScout-$tag.apk"}]""") =
        """{"tag_name":"$tag","html_url":"https://github.com/x/y/releases/tag/$tag","body":"  Fixes\n- scanner  ","draft":$draft,"prerelease":$pre,"assets":$assets,"unknown":1}"""

    @Test fun isNewer_comparesNumerically() {
        assertTrue(UpdateChecker.isNewer("v0.5.0", "0.4.0"))
        assertTrue(UpdateChecker.isNewer("0.10.0", "0.9.9"))
        assertTrue(UpdateChecker.isNewer("1.0", "0.9.9"))
        assertFalse(UpdateChecker.isNewer("v0.4.0", "0.4.0"))
        assertFalse(UpdateChecker.isNewer("v0.3.9", "0.4.0"))
        assertFalse(UpdateChecker.isNewer("1.0.0", "1"))
    }

    @Test fun isNewer_ignoresSuffixesAndRejectsGarbage() {
        assertTrue(UpdateChecker.isNewer("v0.5.0-beta", "0.4.0"))
        assertFalse(UpdateChecker.isNewer("latest", "0.4.0"))
        assertFalse(UpdateChecker.isNewer("", "0.4.0"))
    }

    @Test fun parse_returnsApkLinkNotesAndVersion() {
        val u = UpdateChecker.parse(release("v0.5.0"), "0.4.0")
        assertNotNull(u)
        assertEquals("0.5.0", u!!.version)
        assertEquals("Fixes\n- scanner", u.notes)
        assertTrue(u.downloadUrl.endsWith("ShelfScout-v0.5.0.apk"))
        assertEquals(u.downloadUrl, u.apkUrl)
    }

    @Test fun parse_fallsBackToReleasePageWithoutApk() {
        val u = UpdateChecker.parse(release("v0.5.0", assets = "[]"), "0.4.0")
        assertEquals("https://github.com/x/y/releases/tag/v0.5.0", u!!.downloadUrl)
        assertNull(u.apkUrl)
    }

    @Test fun parse_nullWhenUpToDateDraftPrereleaseOrBadJson() {
        assertNull(UpdateChecker.parse(release("v0.4.0"), "0.4.0"))
        assertNull(UpdateChecker.parse(release("v0.5.0", draft = true), "0.4.0"))
        assertNull(UpdateChecker.parse(release("v0.5.0", pre = true), "0.4.0"))
        assertNull(UpdateChecker.parse("not json", "0.4.0"))
    }

    @Test fun parse_rejectsNonHttpsDownloadLinks() {
        val bad = release("v0.5.0", assets = """[{"name":"a.apk","browser_download_url":"http://evil/a.apk"}]""")
        assertTrue(UpdateChecker.parse(bad, "0.4.0")!!.downloadUrl.startsWith("https://github.com/"))
    }
}
