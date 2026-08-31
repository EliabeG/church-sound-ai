package com.churchsoundai.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class EquipmentIdentityTest {
    @Test
    fun lengthPrefixKeepsDelimiterContainingFieldsUnambiguous() {
        val first = EquipmentIdentity.canonicalKey("MIXER", "A|B", "C", "D")
        val second = EquipmentIdentity.canonicalKey("MIXER", "A", "B|C", "D")

        assertNotEquals(first, second)
    }

    @Test
    fun compatibilityUnicodeAccentsCaseAndWhitespaceShareOneIdentity() {
        val decorated = EquipmentIdentity.canonicalKey(
            "MIXER",
            "  ÁÍ－Ｆｕｌｌ  ",
            " M  12 ",
            " ＭＥＳＡ   LÉGADA ",
        )
        val plain = EquipmentIdentity.canonicalKey(
            "mixer",
            "ai-full",
            "m 12",
            "mesa legada",
        )

        assertEquals(plain, decorated)
    }
}
