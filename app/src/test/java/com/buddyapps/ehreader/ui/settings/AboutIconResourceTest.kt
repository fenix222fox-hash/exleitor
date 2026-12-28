package com.buddyapps.ehreader.ui.settings

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AboutIconResourceTest {
    @Test
    fun aboutScreenUsesRasterIconInsteadOfAdaptiveLauncherXml() {
        val screen = File("src/main/java/com/buddyapps/ehreader/ui/settings/SettingsScreen.kt").readText()
        assertFalse(
            "Sobre não pode carregar o ícone adaptativo com painterResource",
            screen.contains("painterResource(R.mipmap.ic_launcher)")
        )
        assertTrue(screen.contains("painterResource(R.drawable.ic_about_app)"))

        val icon = File("src/main/res/drawable-nodpi/ic_about_app.png")
        assertTrue(icon.isFile)
        val header = icon.inputStream().use { it.readNBytes(8) }
        assertTrue(header.contentEquals(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)))
    }
}
