package com.churchsoundai.app.data

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri

data class OwnedImageGrant(val uri: String, val acquiredAtEpochMillis: Long)

interface EquipmentImagePermissionManager {
    fun acquire(uri: String, acquiredAtEpochMillis: Long): Boolean
    fun release(uri: String)
    fun ownedGrants(): List<OwnedImageGrant>
}

object NoOpEquipmentImagePermissionManager : EquipmentImagePermissionManager {
    override fun acquire(uri: String, acquiredAtEpochMillis: Long) = true
    override fun release(uri: String) = Unit
    override fun ownedGrants() = emptyList<OwnedImageGrant>()
}

/** Owns only grants acquired by the equipment feature, never grants belonging to another feature. */
class AndroidEquipmentImagePermissionManager(context: Context) : EquipmentImagePermissionManager {
    private val resolver = context.contentResolver
    private val preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    override fun acquire(uri: String, acquiredAtEpochMillis: Long): Boolean = runCatching {
        val parsed = Uri.parse(uri)
        require(parsed.scheme.equals(ContentResolver.SCHEME_CONTENT, ignoreCase = true))
        resolver.takePersistableUriPermission(parsed, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        preferences.edit().putLong(KEY_PREFIX + uri, acquiredAtEpochMillis).apply()
        true
    }.getOrDefault(false)

    override fun release(uri: String) {
        runCatching {
            resolver.releasePersistableUriPermission(Uri.parse(uri), Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        preferences.edit().remove(KEY_PREFIX + uri).apply()
    }

    override fun ownedGrants(): List<OwnedImageGrant> = preferences.all.mapNotNull { (key, value) ->
        if (!key.startsWith(KEY_PREFIX) || value !is Long) return@mapNotNull null
        OwnedImageGrant(key.removePrefix(KEY_PREFIX), value)
    }

    private companion object {
        const val PREFERENCES_NAME = "equipment_image_grants"
        const val KEY_PREFIX = "grant:"
    }
}
