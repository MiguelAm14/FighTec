package com.example.fightec

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** and-005: the English file has every string of the Spanish one, and the same placeholders. */
class StringsTest {

    private val entry = Regex("""<string\s+name="([^"]+)"[^>]*>(.*?)</string>""", RegexOption.DOT_MATCHES_ALL)
    private val placeholder = Regex("""%\d+\$[sd]""")

    // Gradle runs unit tests from the module folder (app/)
    private fun strings(folder: String): Map<String, String> =
        entry.findAll(File("src/main/res/$folder/strings.xml").readText())
            .associate { it.groupValues[1] to it.groupValues[2] }

    @Test
    fun english_has_every_spanish_key() {  // I18N-02
        val spanish = strings("values")
        val english = strings("values-en")

        assertTrue("The Spanish file is empty", spanish.size > 50)
        assertEquals("Missing in values-en", emptySet<String>(), spanish.keys - english.keys)
        assertEquals("Only in values-en", emptySet<String>(), english.keys - spanish.keys)
    }

    @Test
    fun translations_keep_the_same_placeholders() {  // I18N-01
        val spanish = strings("values")
        val english = strings("values-en")

        spanish.forEach { (key, text) ->
            val expected = placeholder.findAll(text).map { it.value }.sorted().toList()
            val actual = placeholder.findAll(english.getValue(key)).map { it.value }.sorted().toList()
            assertEquals("Placeholders of $key", expected, actual)
        }
    }

    @Test
    fun no_translation_is_empty() {  // I18N-02
        strings("values-en").forEach { (key, text) -> assertTrue("$key is empty", text.isNotBlank()) }
    }
}
