package com.churchsoundai.app.feature.equipment

import com.churchsoundai.app.domain.model.Equipment
import com.churchsoundai.app.domain.model.EquipmentType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RoutingEquipmentResolverTest {
    @Test
    fun twoSeparatePaRecordsResolveToTheirOwnStableIds() {
        val equipment = listOf(pa("left-pa", 1), pa("right-pa", 1))

        assertEquals("left-pa", equipment.routingSlot(EquipmentType.PA, 0)?.id)
        assertEquals("right-pa", equipment.routingSlot(EquipmentType.PA, 1)?.id)
        assertNull(equipment.routingSlot(EquipmentType.PA, 2))
    }

    @Test
    fun groupedQuantityExpandsPhysicalSlotsAndArchiveRemovalShowsMissing() {
        val grouped = listOf(pa("grouped-pa", 2))
        assertEquals("grouped-pa", grouped.routingSlot(EquipmentType.PA, 0)?.id)
        assertEquals("grouped-pa", grouped.routingSlot(EquipmentType.PA, 1)?.id)
        assertNull(emptyList<Equipment>().routingSlot(EquipmentType.PA, 0))
    }

    private fun pa(id: String, quantity: Int) = Equipment(
        id = id,
        type = EquipmentType.PA,
        displayName = id,
        quantity = quantity,
        createdAtEpochMillis = 1L,
        updatedAtEpochMillis = 1L,
    )
}
