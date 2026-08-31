package com.churchsoundai.app

import org.junit.Assert.assertEquals
import org.junit.Test

class EqualizerDraftPolicyTest {
    @Test fun firstManualGestureCannotCarryNonActionableRecommendedBandsIntoSaveState() {
        val nonActionableVisible = List(15) { index -> if (index in 4..10) -3f else 0f }
        val persisted = List(15) { index -> if (index == 2) 1f else 0f }

        val edited = manualEqValuesAfterEdit(
            wasManual = false,
            visibleValues = nonActionableVisible,
            persistedValues = persisted,
            editedIndex = 7,
            editedValue = -1.5f,
        )

        assertEquals(-1.5f, edited[7], 0f)
        assertEquals(1f, edited[2], 0f)
        assertEquals(0f, edited[4], 0f)
        assertEquals(0f, edited[10], 0f)
    }

    @Test fun subsequentManualGesturesPreserveTheUsersCurrentDraft() {
        val draft = List(15) { index -> if (index == 4) -2f else 0f }
        val persisted = List(15) { 0f }
        val edited = manualEqValuesAfterEdit(true, draft, persisted, 7, 1f)
        assertEquals(-2f, edited[4], 0f)
        assertEquals(1f, edited[7], 0f)
    }
}
