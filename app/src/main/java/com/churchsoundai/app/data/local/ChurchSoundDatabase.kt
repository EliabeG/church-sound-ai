package com.churchsoundai.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.churchsoundai.app.data.EquipmentIdentity

@Database(
    entities = [
        SoundSystemEntity::class,
        EquipmentEntity::class,
        EquipmentSpecificationEntity::class,
        EquipmentSpecificationConflictEntity::class,
        AppMetadataEntity::class,
    ],
    version = 4,
    exportSchema = true,
)
abstract class ChurchSoundDatabase : RoomDatabase() {
    abstract fun equipmentDao(): EquipmentDao

    companion object {
        private const val DATABASE_NAME = "church_sound.db"

        @Volatile
        private var instance: ChurchSoundDatabase? = null

        fun getInstance(context: Context): ChurchSoundDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                ChurchSoundDatabase::class.java,
                DATABASE_NAME,
            ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4).build().also { instance = it }
        }

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE equipment ADD COLUMN identityKey TEXT NOT NULL DEFAULT ''")
                rebuildCanonicalIdentityIndex(db)
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // v2 used delimiter concatenation. Rebuild with length-prefixed components,
                // which is injective even when user fields contain delimiter characters.
                db.execSQL("DROP INDEX IF EXISTS index_equipment_systemId_identityKey")
                rebuildCanonicalIdentityIndex(db)
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS equipment_specification_conflicts (
                        id TEXT NOT NULL PRIMARY KEY,
                        equipmentId TEXT NOT NULL,
                        kind TEXT NOT NULL,
                        numberValue REAL,
                        secondaryNumberValue REAL,
                        textValue TEXT,
                        sortOrder INTEGER NOT NULL,
                        conflictReason TEXT NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_equipment_specification_conflicts_equipmentId " +
                        "ON equipment_specification_conflicts(equipmentId)",
                )
                // v1-v3 did not enforce one value per kind. Preserve every losing row in a
                // quarantine table and keep the deterministic first (sortOrder, id) as winner.
                db.execSQL(
                    """
                    INSERT OR REPLACE INTO equipment_specification_conflicts (
                        id, equipmentId, kind, numberValue, secondaryNumberValue, textValue, sortOrder, conflictReason
                    )
                    SELECT duplicate.id, duplicate.equipmentId, duplicate.kind, duplicate.numberValue,
                           duplicate.secondaryNumberValue, duplicate.textValue, duplicate.sortOrder,
                           'DUPLICATE_KIND_MIGRATED'
                    FROM equipment_specifications AS duplicate
                    WHERE EXISTS (
                        SELECT 1 FROM equipment_specifications AS winner
                        WHERE winner.equipmentId = duplicate.equipmentId
                          AND winner.kind = duplicate.kind
                          AND (
                              winner.sortOrder < duplicate.sortOrder OR
                              (winner.sortOrder = duplicate.sortOrder AND winner.id < duplicate.id)
                          )
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    DELETE FROM equipment_specifications
                    WHERE id IN (SELECT id FROM equipment_specification_conflicts)
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS index_equipment_specifications_equipmentId_kind " +
                        "ON equipment_specifications(equipmentId, kind)",
                )
            }
        }

        private fun rebuildCanonicalIdentityIndex(db: SupportSQLiteDatabase) {
            // Older versions allowed identities that become equivalent after compatibility
            // normalization. Keep every row and assign the canonical key to the deterministic
            // first row; later collisions retain stable legacy keys without silent data loss.
            val usedBySystem = mutableMapOf<String, MutableSet<String>>()
            db.query(
                """
                SELECT id, systemId, type, manufacturer, model, displayName
                FROM equipment
                ORDER BY systemId, sortOrder, createdAtEpochMillis, id
                """.trimIndent(),
            ).use { cursor ->
                val idColumn = cursor.getColumnIndexOrThrow("id")
                val systemColumn = cursor.getColumnIndexOrThrow("systemId")
                val typeColumn = cursor.getColumnIndexOrThrow("type")
                val manufacturerColumn = cursor.getColumnIndexOrThrow("manufacturer")
                val modelColumn = cursor.getColumnIndexOrThrow("model")
                val displayNameColumn = cursor.getColumnIndexOrThrow("displayName")

                while (cursor.moveToNext()) {
                    val id = cursor.getString(idColumn)
                    val systemId = cursor.getString(systemColumn)
                    val canonical = EquipmentIdentity.canonicalKey(
                        type = cursor.getString(typeColumn),
                        manufacturer = cursor.getString(manufacturerColumn),
                        model = cursor.getString(modelColumn),
                        displayName = cursor.getString(displayNameColumn),
                    )
                    val used = usedBySystem.getOrPut(systemId) { mutableSetOf() }
                    val migratedKey = collisionSafeLegacyKey(canonical, id, used)
                    db.execSQL(
                        "UPDATE equipment SET identityKey = ? WHERE id = ?",
                        arrayOf(migratedKey, id),
                    )
                }
            }
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS index_equipment_systemId_identityKey " +
                    "ON equipment(systemId, identityKey)",
            )
        }

        private fun collisionSafeLegacyKey(
            canonical: String,
            id: String,
            used: MutableSet<String>,
        ): String {
            if (used.add(canonical)) return canonical
            var sequence = 1
            while (true) {
                val suffix = if (sequence == 1) id else "$id:$sequence"
                val candidate = "$canonical|#legacy-duplicate:$suffix"
                if (used.add(candidate)) return candidate
                sequence += 1
            }
        }
    }
}
