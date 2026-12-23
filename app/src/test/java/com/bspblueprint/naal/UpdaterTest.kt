package com.bspblueprint.naal

import com.bspblueprint.naal.update.Updater
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.IOException

class UpdaterTest {
    private fun json(tag: String, vararg files: String) =
        """{"tag_name":"$tag","assets":[${files.joinToString { """{"name":"$it","size":11403754,"digest":"sha256:ab12","browser_download_url":"https://github.com/x/$it"}""" }}]}"""

    @Test fun `reads the build number and the APK from a release`() {
        val r = Updater.parse(json("v1.0.23", "notes.txt", "Naal-1.0.23.apk"))
        assertEquals(23, r.number)
        assertEquals("1.0.23", r.name)
        assertEquals("https://github.com/x/Naal-1.0.23.apk", r.url)
        assertEquals("ab12", r.sha256)
    }

    @Test fun `a release without an APK is no update`() { assertThrows(IOException::class.java) { Updater.parse(json("v1.0.23", "notes.txt")) } }
}
