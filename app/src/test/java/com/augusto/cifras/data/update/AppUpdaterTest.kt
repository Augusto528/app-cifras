package com.augusto.cifras.data.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File

class AppUpdaterTest {
    private fun release(tag: String, asset: String, digest: String = "\"sha256:abc\"") =
        """{"tag_name":"$tag","draft":false,"assets":[{"name":"$asset","size":123,"digest":$digest,
           "browser_download_url":"https://github.com/x/$asset"}]}"""

    @Test
    fun readsVersionAndApkFromRelease() {
        assertEquals(
            AppUpdate(81, "https://github.com/x/cifras-81.apk", 123, "abc"),
            AppUpdater.parseLatestRelease(release("versao-81", "cifras-81.apk")),
        )
    }

    @Test
    fun missingDigestIsAccepted() {
        assertNull(AppUpdater.parseLatestRelease(release("versao-81", "cifras-81.apk", "null"))!!.sha256)
    }

    @Test
    fun ignoresOtherReleasesAndMissingApk() {
        assertNull(AppUpdater.parseLatestRelease(release("ultima-versao", "cifras-81.apk")))
        assertNull(AppUpdater.parseLatestRelease(release("versao-81", "notas.txt")))
        assertNull(AppUpdater.parseLatestRelease("""{"tag_name":"versao-81"}"""))
    }

    @Test
    fun hashesFile() {
        val file = File.createTempFile("apk", null).apply { writeText("abc"); deleteOnExit() }
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", AppUpdater.sha256(file))
    }
}
