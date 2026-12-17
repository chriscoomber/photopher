package photopher.core.grouping

import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class NameOrderTest {
    private val order = NameOrder.forLocale(Locale.ENGLISH)

    private fun sorted(vararg names: String) = names.sortedWith(order)

    @Test
    fun `ignores capitals`() {
        assertEquals(listOf("apple", "Banana", "cherry", "Date"), sorted("cherry", "Banana", "Date", "apple"))
    }

    @Test
    fun `puts accented letters next to their plain ones`() {
        assertEquals(listOf("Apple", "Eagle", "Éclair", "Zebra"), sorted("Zebra", "Éclair", "Apple", "Eagle"))
    }

    @Test
    fun `orders a run of digits by its value`() {
        assertEquals(listOf("Trip 1", "Trip 2", "Trip 10", "Trip 100"), sorted("Trip 10", "Trip 2", "Trip 100", "Trip 1"))
    }

    @Test
    fun `orders several runs of digits in one name each by value`() {
        assertEquals(
            listOf("2019 part 2", "2019 part 10", "2020 part 1"),
            sorted("2020 part 1", "2019 part 10", "2019 part 2"),
        )
    }

    @Test
    fun `orders numbers longer than any machine number by value`() {
        assertEquals(
            listOf("x 99999999999999999999", "x 100000000000000000000"),
            sorted("x 100000000000000000000", "x 99999999999999999999"),
        )
    }

    @Test
    fun `treats leading zeros as the same value`() {
        assertEquals(0, order.compare("Photo 007", "Photo 7"))
    }

    @Test
    fun `finds names differing only in capitals equal`() {
        assertEquals(0, order.compare("Holiday", "holiday"))
    }

    @Test
    fun `a name that is the start of another comes first`() {
        assertTrue(order.compare("Trip", "Trip 2") < 0)
        assertTrue(order.compare("Trip 2", "Trip 2b") < 0)
    }

    @Test
    fun `digits come before letters at the same place`() {
        assertTrue(order.compare("a1", "ab") < 0)
    }

    @Test
    fun `an empty name comes first`() {
        assertTrue(order.compare("", "a") < 0)
        assertEquals(0, order.compare("", ""))
    }
}
