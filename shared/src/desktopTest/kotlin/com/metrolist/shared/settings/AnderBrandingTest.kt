package com.metrolist.shared.settings

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/** T69: the visible names. The home style choice reads Metrolist, Mural, Slate; the app is called Ander. */
class AnderBrandingTest {
    private fun file(path: String): File {
        return listOf(File(path), File("shared/$path")).first { it.exists() }
    }

    private fun stringOf(
        xml: String,
        name: String,
    ): String {
        return Regex("""<string name="$name"[^>]*>([^<]*)</string>""").find(xml)!!.groupValues[1]
    }

    @Test
    fun homeStyleLabelsAreMetrolistMuralSlate() {
        val xml = file("src/commonMain/composeResources/values/metroloop_strings.xml").readText()
        assertEquals("Metrolist", stringOf(xml, "metroloop_option_metrolist"))
        assertEquals("Mural", stringOf(xml, "metroloop_home_style_a"))
        assertEquals("Slate", stringOf(xml, "metroloop_home_style_b"))
    }

    @Test
    fun appNameIsAnder() {
        val xml = file("src/commonMain/composeResources/values/strings.xml").readText()
        assertEquals("Ander", stringOf(xml, "app_name"))
    }
}
