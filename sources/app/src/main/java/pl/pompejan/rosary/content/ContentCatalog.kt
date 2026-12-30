package pl.pompejan.rosary.content

/** A single prayer row on a main page. */
data class ContentItem(
    val id: Int,
    val label: String,
    val bookText: String,
    val hasHands: Boolean
)

/** One of the five main pages. */
data class ContentPage(
    val id: Int,
    val title: String,
    val items: List<ContentItem>
)

enum class ClosingPrayer { BLAGALNA, DZIEKCZYNNA }

/**
 * The only mapping from page/item IDs to Polish labels and prayer texts.
 * IDs are stable: they are persisted in SharedPreferences.
 */
object ContentCatalog {

    const val NOVENA_DAYS = 54
    const val PAGE_COUNT = 5
    const val ITEMS_PER_DAY = 23
    const val BLAGALNA_LAST_DAY = 27
    const val CLOSING_ITEM_ID = 20

    const val START_BODY =
        "Codziennie przez 54 dni odmawiasz trzy części różańca świętego w jednej intencji."

    val pages: List<ContentPage> = listOf(
        ContentPage(
            1,
            "Początek",
            listOf(
                ContentItem(1, "Modlitwa początkowa, znak Krzyża i Credo", PrayerTexts.item1, false),
                ContentItem(2, "Ojcze nasz", PrayerTexts.item2, false),
                ContentItem(3, "3 x Zdrowaś Maryjo", PrayerTexts.item3, false),
                ContentItem(4, "Chwała Ojcu", PrayerTexts.item4, false)
            )
        ),
        ContentPage(
            2,
            "Tajemnice radosne",
            listOf(
                ContentItem(5, "Zwiastowanie NMP", PrayerTexts.item5, true),
                ContentItem(6, "Nawiedzenie Św. Elżbiety", PrayerTexts.item6, true),
                ContentItem(7, "Narodzenie Pana Jezusa", PrayerTexts.item7, true),
                ContentItem(8, "Ofiarowanie Pana Jezusa w świątyni", PrayerTexts.item8, true),
                ContentItem(9, "Odnalezienie Pana Jezusa w świątyni", PrayerTexts.item9, true)
            )
        ),
        ContentPage(
            3,
            "Tajemnice bolesne",
            listOf(
                ContentItem(10, "Modlitwa Pana Jezusa w Ogrójcu", PrayerTexts.item10, true),
                ContentItem(11, "Biczowanie Pana Jezusa", PrayerTexts.item11, true),
                ContentItem(12, "Cierniem ukoronowanie Pana Jezusa", PrayerTexts.item12, true),
                ContentItem(13, "Dźwiganie krzyża na Kalwarię", PrayerTexts.item13, true),
                ContentItem(14, "Ukrzyżowanie i śmierć Pana Jezusa", PrayerTexts.item14, true)
            )
        ),
        ContentPage(
            4,
            "Tajemnice chwalebne",
            listOf(
                ContentItem(15, "Zmartwychwstanie Pana Jezusa", PrayerTexts.item15, true),
                ContentItem(16, "Wniebowstąpienie Pana Jezusa", PrayerTexts.item16, true),
                ContentItem(17, "Zesłanie Ducha Świętego", PrayerTexts.item17, true),
                ContentItem(18, "Wniebowzięcie NMP", PrayerTexts.item18, true),
                ContentItem(19, "Ukoronowanie NMP na Królową nieba i ziemi", PrayerTexts.item19, true)
            )
        ),
        ContentPage(
            5,
            "Zakończenie",
            listOf(
                ContentItem(20, "Modlitwa błagalna", PrayerTexts.item20Blagalna, false),
                ContentItem(21, "Pod Twoją Obronę", PrayerTexts.item21, false),
                ContentItem(22, "3 x Królowo Różańca Świętego", PrayerTexts.item22, false),
                ContentItem(23, "Znak Krzyża", PrayerTexts.item23, false)
            )
        )
    )

    val allItems: List<ContentItem> = pages.flatMap { it.items }
    private val byId: Map<Int, ContentItem> = allItems.associateBy { it.id }

    val sharedHandsText: String = PrayerTexts.hands

    fun page(pageId: Int): ContentPage = pages.first { it.id == pageId }

    fun item(itemId: Int): ContentItem = byId.getValue(itemId)

    fun itemIdsForPage(pageId: Int): Set<Int> = page(pageId).items.map { it.id }.toSet()

    fun closingPrayerFor(day: Int): ClosingPrayer =
        if (day <= BLAGALNA_LAST_DAY) ClosingPrayer.BLAGALNA else ClosingPrayer.DZIEKCZYNNA

    fun labelForDay(itemId: Int, day: Int): String =
        if (itemId == CLOSING_ITEM_ID) {
            when (closingPrayerFor(day)) {
                ClosingPrayer.BLAGALNA -> "Modlitwa błagalna"
                ClosingPrayer.DZIEKCZYNNA -> "Modlitwa dziękczynna"
            }
        } else {
            item(itemId).label
        }

    fun bookTextForDay(itemId: Int, day: Int): String =
        if (itemId == CLOSING_ITEM_ID) {
            when (closingPrayerFor(day)) {
                ClosingPrayer.BLAGALNA -> PrayerTexts.item20Blagalna
                ClosingPrayer.DZIEKCZYNNA -> PrayerTexts.item20Dziekczynna
            }
        } else {
            item(itemId).bookText
        }
}
