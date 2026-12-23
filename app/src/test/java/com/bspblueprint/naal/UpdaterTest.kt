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

    @Test fun `knows its own downloads by their names`() {
        assertEquals(56, Updater.number("Naal-1.0.56.apk"))
        assertEquals(56, Updater.number("Naal-1.0.56.part"))
        for (f in listOf("update.apk", "Naal-1.0.apk", "Naal-1.0.56.apk.bak", "notes.txt")) assertEquals(f, null, Updater.number(f))
    }

    @Test fun `reads the version from the address of the release page`() {
        val r = Updater.parsePage("https://github.com/bspblueprint/naal_launcher/releases/tag/v1.0.40")
        assertEquals(40, r.number)
        assertEquals("1.0.40", r.name)
        assertEquals(true, r.url.endsWith("/releases/download/v1.0.40/Naal-1.0.40.apk"))
        assertThrows(IOException::class.java) { Updater.parsePage("https://github.com/login") }
    }
}
