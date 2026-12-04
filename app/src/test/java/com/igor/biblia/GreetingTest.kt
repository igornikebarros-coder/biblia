package com.igor.biblia

import com.igor.biblia.ui.dateSubtitle
import com.igor.biblia.ui.firstNameOf
import com.igor.biblia.ui.greetingText
import com.igor.biblia.ui.greetingWord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class GreetingTest {
    @Test fun hours() {
        listOf(5, 8, 11).forEach { assertEquals("Bom dia", greetingWord(it)) }
        listOf(12, 15, 17).forEach { assertEquals("Boa tarde", greetingWord(it)) }
        listOf(18, 22, 23, 0, 3, 4).forEach { assertEquals("Boa noite", greetingWord(it)) }
    }

    @Test fun withAndWithoutName() {
        assertEquals("Bom dia, Igor", greetingText(9, "Igor Barros"))
        assertEquals("Bom dia, Maria", greetingText(9, "  Maria  "))
        assertEquals("Bom dia!", greetingText(9, null))
        assertEquals("Bom dia!", greetingText(9, "  "))
        assertEquals("Boa noite, Igor", greetingText(0, "Igor"))
        assertEquals("Boa tarde!", greetingText(14, null))
    }

    @Test fun firstName() {
        assertEquals("Igor", firstNameOf("Igor Barros"))
        assertNull(firstNameOf(null))
        assertNull(firstNameOf("   "))
    }

    @Test fun datePtBr() {
        val s = dateSubtitle(LocalDate.of(2026, 12, 4))
        assertEquals("Sexta-feira, 4 de dezembro", s)
    }
}
