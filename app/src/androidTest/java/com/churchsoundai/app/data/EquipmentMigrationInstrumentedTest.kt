package com.churchsoundai.app.data

import android.content.Context
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.churchsoundai.app.data.local.ChurchSoundDatabase
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EquipmentMigrationInstrumentedTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val databaseName = "equipment-migration-${System.nanoTime()}.db"
    private var reopened: ChurchSoundDatabase? = null

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        ChurchSoundDatabase::class.java,
    )

    @After
    fun tearDown() {
        reopened?.close()
        context.deleteDatabase(databaseName)
    }

    @Test
    fun migrationOneToTwoPreservesCollisionsCanonicalizesAndReopensRoom() {
        helper.createDatabase(databaseName, 1).apply {
            insertVersionOneFixtures(this)
            close()
        }

        val migrated = helper.runMigrationsAndValidate(
            databaseName,
            4,
            true,
            ChurchSoundDatabase.MIGRATION_1_2,
            ChurchSoundDatabase.MIGRATION_2_3,
            ChurchSoundDatabase.MIGRATION_3_4,
        )
        assertMigratedLegacyRows(migrated)
        migrated.close()

        reopened = Room.databaseBuilder(context, ChurchSoundDatabase::class.java, databaseName)
            .addMigrations(
                ChurchSoundDatabase.MIGRATION_1_2,
                ChurchSoundDatabase.MIGRATION_2_3,
                ChurchSoundDatabase.MIGRATION_3_4,
            )
            .build()
        assertMigratedLegacyRows(requireNotNull(reopened).openHelper.writableDatabase)
    }

    @Test
    fun migrationTwoToThreeRekeysDelimiterFieldsAndCompatibilityUnicodeWithoutLoss() {
        val name = "$databaseName-v2"
        context.deleteDatabase(name)
        try {
            helper.createDatabase(name, 2).apply {
                insertVersionTwoUnicodeFixtures(this)
                close()
            }
            val migrated = helper.runMigrationsAndValidate(
                name,
                3,
                true,
                ChurchSoundDatabase.MIGRATION_2_3,
            )
            val canonicalMesa = EquipmentIdentity.canonicalKey("MIXER", "A|B", "C", "Mesa")
            migrated.query("SELECT id, identityKey FROM equipment ORDER BY sortOrder").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(canonicalMesa, cursor.getString(1))
                assertTrue(cursor.moveToNext())
                assertTrue(cursor.getString(1).startsWith("$canonicalMesa|#legacy-duplicate:"))
            }
            migrated.close()
        } finally {
            context.deleteDatabase(name)
        }
    }

    @Test
    fun migrationThreeToFourQuarantinesDuplicateSpecificationWithoutSilentLoss() {
        val name = "$databaseName-v3"
        context.deleteDatabase(name)
        try {
            helper.createDatabase(name, 3).apply {
                execSQL(
                    "INSERT INTO sound_systems(id,name,createdAtEpochMillis,updatedAtEpochMillis) " +
                        "VALUES('current-system','Meu Sistema',1,1)",
                )
                execSQL(
                    """
                    INSERT INTO equipment(
                        id,systemId,type,identityKey,displayName,manufacturer,model,quantity,amplificationMode,
                        notes,imageUri,sortOrder,archivedAtEpochMillis,createdAtEpochMillis,updatedAtEpochMillis
                    ) VALUES(
                        'duplicate-spec','current-system','PA','pa-key','PA','Oneal','OPB',1,'ACTIVE',
                        NULL,NULL,0,NULL,1,1
                    )
                    """.trimIndent(),
                )
                execSQL(
                    "INSERT INTO equipment_specifications VALUES('power-a','duplicate-spec','POWER_RMS',230,NULL,NULL,0)",
                )
                execSQL(
                    "INSERT INTO equipment_specifications VALUES('power-b','duplicate-spec','POWER_RMS',999,NULL,NULL,1)",
                )
                close()
            }

            val migrated = helper.runMigrationsAndValidate(
                name,
                4,
                true,
                ChurchSoundDatabase.MIGRATION_3_4,
            )
            migrated.query(
                "SELECT id,numberValue FROM equipment_specifications WHERE equipmentId='duplicate-spec'",
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("power-a", cursor.getString(0))
                assertEquals(230.0, cursor.getDouble(1), 0.0)
                assertTrue(!cursor.moveToNext())
            }
            migrated.query(
                "SELECT id,numberValue,conflictReason FROM equipment_specification_conflicts " +
                    "WHERE equipmentId='duplicate-spec'",
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("power-b", cursor.getString(0))
                assertEquals(999.0, cursor.getDouble(1), 0.0)
                assertEquals("DUPLICATE_KIND_MIGRATED", cursor.getString(2))
                assertTrue(!cursor.moveToNext())
            }
            migrated.close()
        } finally {
            context.deleteDatabase(name)
        }
    }

    private fun insertVersionOneFixtures(database: SupportSQLiteDatabase) {
        database.execSQL(
            "INSERT INTO sound_systems(id,name,createdAtEpochMillis,updatedAtEpochMillis) " +
                "VALUES('current-system','Meu Sistema',1,1)",
        )
        listOf(
            """
            INSERT INTO equipment(
                id,systemId,type,displayName,manufacturer,model,quantity,amplificationMode,
                notes,imageUri,sortOrder,archivedAtEpochMillis,createdAtEpochMillis,updatedAtEpochMillis
            ) VALUES(
                'legacy-equipment','current-system','MIXER','  MÉSA   LEGADA  ','ÁMW','M12',1,NULL,
                NULL,NULL,0,NULL,1,1
            )
            """,
            """
            INSERT INTO equipment(
                id,systemId,type,displayName,manufacturer,model,quantity,amplificationMode,
                notes,imageUri,sortOrder,archivedAtEpochMillis,createdAtEpochMillis,updatedAtEpochMillis
            ) VALUES(
                'legacy-duplicate','current-system','MIXER','mesa legada','amw',' m12 ',1,NULL,
                NULL,NULL,1,NULL,2,2
            )
            """,
            """
            INSERT INTO equipment(
                id,systemId,type,displayName,manufacturer,model,quantity,amplificationMode,
                notes,imageUri,sortOrder,archivedAtEpochMillis,createdAtEpochMillis,updatedAtEpochMillis
            ) VALUES(
                'legacy-whitespace','current-system','EQUALIZER','Ｅｑｕａｌｉｚａｄｏｒ   Palco','Ｍａｒｃａ   do Som',' ＥＱ  １５ ',1,NULL,
                NULL,NULL,2,NULL,3,3
            )
            """,
        ).forEach { database.execSQL(it.trimIndent()) }
        database.execSQL(
            """
            INSERT INTO equipment_specifications(
                id,equipmentId,kind,numberValue,secondaryNumberValue,textValue,sortOrder
            ) VALUES('legacy-equipment:CHANNELS','legacy-equipment','CHANNELS',12,NULL,NULL,0)
            """.trimIndent(),
        )
    }

    private fun assertMigratedLegacyRows(database: SupportSQLiteDatabase) {
        database.query(
            "SELECT id, identityKey FROM equipment WHERE id LIKE 'legacy-%' ORDER BY sortOrder",
        ).use { cursor ->
            val rows = buildList {
                while (cursor.moveToNext()) add(cursor.getString(0) to cursor.getString(1))
            }
            assertEquals(3, rows.size)
            val canonicalMesa = EquipmentIdentity.canonicalKey("MIXER", "AMW", "M12", "Mesa Legada")
            assertEquals(canonicalMesa, rows[0].second)
            assertTrue(rows[1].second.startsWith("$canonicalMesa|#legacy-duplicate:"))
            assertTrue(rows[0].second != rows[1].second)
            assertEquals(
                EquipmentIdentity.canonicalKey("EQUALIZER", "Marca do Som", "EQ 15", "Equalizador Palco"),
                rows[2].second,
            )
        }
        database.query(
            "SELECT COUNT(*) FROM equipment_specifications WHERE equipmentId = 'legacy-equipment' AND numberValue = 12",
        ).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(1, cursor.getInt(0))
        }
    }

    private fun insertVersionTwoUnicodeFixtures(database: SupportSQLiteDatabase) {
        database.execSQL(
            "INSERT INTO sound_systems(id,name,createdAtEpochMillis,updatedAtEpochMillis) " +
                "VALUES('current-system','Meu Sistema',1,1)",
        )
        listOf(
            """
            INSERT INTO equipment(
                id,systemId,type,identityKey,displayName,manufacturer,model,quantity,amplificationMode,
                notes,imageUri,sortOrder,archivedAtEpochMillis,createdAtEpochMillis,updatedAtEpochMillis
            ) VALUES(
                'v2-fullwidth','current-system','MIXER','old-fullwidth-key','Ｍｅｓａ','A|B','C',1,NULL,
                NULL,NULL,0,NULL,1,1
            )
            """,
            """
            INSERT INTO equipment(
                id,systemId,type,identityKey,displayName,manufacturer,model,quantity,amplificationMode,
                notes,imageUri,sortOrder,archivedAtEpochMillis,createdAtEpochMillis,updatedAtEpochMillis
            ) VALUES(
                'v2-ascii','current-system','MIXER','old-ascii-key','Mesa','A|B','C',1,NULL,
                NULL,NULL,1,NULL,2,2
            )
            """,
        ).forEach { database.execSQL(it.trimIndent()) }
    }
}
