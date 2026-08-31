package com.churchsoundai.app.data

import java.text.Normalizer
import java.util.Locale

/** One canonical business identity shared by runtime writes and legacy migrations. */
internal object EquipmentIdentity {
    private val combiningMarks = Regex("\\p{M}+")
    private val whitespace = Regex("\\s+")

    fun canonicalKey(
        type: String,
        manufacturer: String?,
        model: String?,
        displayName: String,
    ): String = listOf(type, manufacturer.orEmpty(), model.orEmpty(), displayName)
        .map(::canonicalPart)
        .joinToString(separator = "") { part -> "${part.length}:$part" }

    private fun canonicalPart(value: String): String = Normalizer.normalize(value, Normalizer.Form.NFKD)
        .replace(combiningMarks, "")
        .lowercase(Locale.ROOT)
        .trim()
        .replace(whitespace, " ")
}
