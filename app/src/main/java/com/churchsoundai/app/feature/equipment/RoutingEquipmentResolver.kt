package com.churchsoundai.app.feature.equipment

import com.churchsoundai.app.domain.model.Equipment
import com.churchsoundai.app.domain.model.EquipmentType

/** Resolves physical diagram slots to stable persisted equipment IDs. */
internal fun List<Equipment>.routingSlot(type: EquipmentType, slot: Int = 0): Equipment? {
    if (slot < 0) return null
    var currentSlot = 0
    filter { it.type == type }.forEach { item ->
        repeat(item.quantity.coerceAtLeast(1)) {
            if (currentSlot == slot) return item
            currentSlot++
        }
    }
    return null
}
