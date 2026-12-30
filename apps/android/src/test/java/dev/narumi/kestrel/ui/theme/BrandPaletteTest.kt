package dev.narumi.kestrel.ui.theme

import androidx.compose.ui.graphics.Color
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test

class BrandPaletteTest {
    @Test
    fun defaultThemesUseSharedPrimaryColors() {
        val palette = checkNotNull(javaClass.getResource("/palette.json")).readText()
        val colors = Json.parseToJsonElement(palette).jsonObject
        val primary = colors.getValue("primary").jsonObject

        for ((name, scheme) in listOf("light" to LightColorScheme, "dark" to DarkColorScheme)) {
            val hex = primary.getValue(name).jsonPrimitive.content
            val rgb = hex.removePrefix("#").toLong(16)
            assertEquals(name, Color(0xFF000000 or rgb), scheme.primary)
        }
    }
}
