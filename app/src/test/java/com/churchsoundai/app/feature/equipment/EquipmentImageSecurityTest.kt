package com.churchsoundai.app.feature.equipment

import java.io.ByteArrayInputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EquipmentImageSecurityTest {
    @Test
    fun boundedSourceAcceptsLimitAndRejectsUnknownLengthStreamBeyondLimit() {
        val exact = ByteArray(20 * 1_024 * 1_024)
        assertEquals(exact.size, requireNotNull(readBoundedImageBytes(ByteArrayInputStream(exact))).size)

        val oversized = ByteArray(exact.size + 1)
        assertNull(readBoundedImageBytes(ByteArrayInputStream(oversized)))
    }
}
