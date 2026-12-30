package pl.pompejan.rosary.content

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ContentCatalogTest {

    @Test
    fun `there are five pages in order`() {
        assertEquals(5, ContentCatalog.pages.size)
        assertEquals(
            listOf("Początek", "Tajemnice radosne", "Tajemnice bolesne", "Tajemnice chwalebne", "Zakończenie"),
            ContentCatalog.pages.map { it.title }
        )
    }

    @Test
    fun `there are twenty three uniquely identified items`() {
        assertEquals(23, ContentCatalog.allItems.size)
        assertEquals((1..23).toList(), ContentCatalog.allItems.map { it.id })
        assertEquals(23, ContentCatalog.allItems.map { it.id }.distinct().size)
    }

    @Test
    fun `every item has a label and a prayer text`() {
        ContentCatalog.allItems.forEach { item ->
            assertTrue("empty label for ${item.id}", item.label.isNotBlank())
            assertTrue("empty text for ${item.id}", item.bookText.isNotBlank())
        }
    }

    @Test
    fun `hands icon appears on every mystery row only`() {
        val pagesWithHands = ContentCatalog.pages.filter { page ->
            page.items.any { it.hasHands }
        }
        assertEquals(listOf(2, 3, 4), pagesWithHands.map { it.id })
        pagesWithHands.forEach { page ->
            assertTrue(page.items.all { it.hasHands })
            assertEquals(5, page.items.size)
        }
        assertEquals(15, ContentCatalog.allItems.count { it.hasHands })
    }

    @Test
    fun `item twenty is the only dynamic closing prayer`() {
        assertTrue(ContentCatalog.item(20).bookText.isNotBlank())
        assertTrue(
            ContentCatalog.bookTextForDay(20, 1) != ContentCatalog.bookTextForDay(20, 54)
        )
        assertEquals("Modlitwa błagalna", ContentCatalog.labelForDay(20, 1))
        assertEquals("Modlitwa dziękczynna", ContentCatalog.labelForDay(20, 54))
    }

    @Test
    fun `closing page texts match the source`() {
        assertTrue(ContentCatalog.item(21).bookText.startsWith("Pod Twoją obronę uciekamy się"))
        assertTrue(ContentCatalog.item(22).bookText.startsWith("Królowo Różańca Świętego"))
        assertTrue(ContentCatalog.item(23).bookText.startsWith("W imię Ojca i Syna"))
    }

    @Test
    fun `no prayer text contains markdown or surrounding whitespace`() {
        ContentCatalog.allItems.forEach { item ->
            assertEquals(item.bookText.trim(), item.bookText)
            assertFalse(item.bookText.contains("```"))
            assertFalse(item.bookText.contains("**"))
            assertFalse(item.bookText.contains("#"))
        }
        assertEquals(ContentCatalog.sharedHandsText.trim(), ContentCatalog.sharedHandsText)
    }

    @Test
    fun `approved typo fixes are present`() {
        assertEquals("3 x Zdrowaś Maryjo", ContentCatalog.item(3).label)
        assertEquals(
            "Codziennie przez 54 dni odmawiasz trzy części różańca świętego w jednej intencji.",
            ContentCatalog.START_BODY
        )
    }

    @Test
    fun `shared hands text contains all required paragraphs`() {
        val text = ContentCatalog.sharedHandsText
        assertTrue(text.contains("10 x Zdrowaś Maryjo"))
        assertTrue(text.contains("Chwała Ojcu"))
        assertTrue(text.contains("O mój Jezu, przebacz nam nasze grzechy"))
        assertTrue(text.contains("Maksymiliana Marii Kolbego"))
        assertTrue(text.contains("O Maryjo bez grzechu poczęta"))
    }

    @Test
    fun `all labels are Polish without english ui words`() {
        val english = listOf("Start date", "Settings", "Calendar", "Day", "Next", "Previous")
        ContentCatalog.allItems.forEach { item ->
            english.forEach { word ->
                assertFalse("English word '$word' in ${item.id}", item.label.contains(word))
            }
        }
    }
}
