package com.churchsoundai.app.debug

import android.content.Context
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.churchsoundai.app.data.EquipmentRepositoryImpl
import com.churchsoundai.app.data.EquipmentIdentity
import com.churchsoundai.app.data.local.ChurchSoundDatabase
import com.churchsoundai.app.domain.model.EquipmentFormInput
import com.churchsoundai.app.domain.model.EquipmentType
import com.churchsoundai.app.domain.repository.EquipmentDuplicateException
import com.churchsoundai.app.domain.repository.EquipmentConflictException
import com.churchsoundai.app.domain.repository.EquipmentIdempotencyConflictException
import com.churchsoundai.app.domain.validation.EquipmentValidator
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Device-only release gate packaged exclusively in the debuggable APK. */
@RunWith(AndroidJUnit4::class)
class Photo01DeviceGateTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val openDatabases = mutableListOf<ChurchSoundDatabase>()
    private val databaseNames = mutableListOf<String>()

    @get:Rule
    val migrationHelper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        ChurchSoundDatabase::class.java,
    )

    @After
    fun tearDown() {
        openDatabases.forEach(ChurchSoundDatabase::close)
        databaseNames.forEach(context::deleteDatabase)
    }

    @Test
    fun realCrudArchiveRestoreAndReopenPersist() = runTest {
        val name = "photo01-persistence-${System.nanoTime()}.db"
        databaseNames += name
        fun open() = Room.databaseBuilder(context, ChurchSoundDatabase::class.java, name).build()

        val firstDatabase = open().also(openDatabases::add)
        val firstRepository = EquipmentRepositoryImpl(firstDatabase.equipmentDao(), clock = { 2_000L })
        firstRepository.initialize()
        val draft = validated(
            EquipmentFormInput(
                creationToken = "device-persistent-id",
                type = EquipmentType.MIXER,
                displayName = "Mesa persistente no aparelho",
                channels = "8",
            ),
        )
        firstRepository.create(draft)
        val current = requireNotNull(firstRepository.observe("device-persistent-id").first())
        firstRepository.update(
            current.id,
            draft.copy(displayName = "Mesa editada no aparelho", expectedUpdatedAtEpochMillis = current.updatedAtEpochMillis),
        )
        firstRepository.archive(current.id)
        assertTrue(firstRepository.observeArchived().first().any { it.id == current.id })
        firstRepository.restore(current.id)
        firstDatabase.close()
        openDatabases.remove(firstDatabase)

        val reopened = open().also(openDatabases::add)
        val reopenedRepository = EquipmentRepositoryImpl(reopened.equipmentDao(), clock = { 3_000L })
        reopenedRepository.initialize()
        assertEquals("Mesa editada no aparelho", reopenedRepository.observe(current.id).first()?.displayName)
        assertTrue(reopenedRepository.observeActive().first().any { it.id == current.id })
    }

    @Test
    fun createIsIdempotentAcrossRepositoryRecreationAndRejectsVisualDuplicate() = runTest {
        val database = Room.inMemoryDatabaseBuilder(context, ChurchSoundDatabase::class.java)
            .allowMainThreadQueries().build().also(openDatabases::add)
        val repository = EquipmentRepositoryImpl(database.equipmentDao(), clock = { 4_000L })
        repository.initialize()
        val input = EquipmentFormInput(
            creationToken = "stable-request-id",
            type = EquipmentType.MIXER,
            displayName = "Mesa transmissão",
            manufacturer = "Marca",
            model = "Modelo 1",
        )
        val draft = validated(input)
        repository.create(draft)
        EquipmentRepositoryImpl(database.equipmentDao(), clock = { 5_000L }).create(draft)
        assertEquals(1, repository.observeActive().first().count { it.id == "stable-request-id" })

        try {
            repository.create(draft.copy(displayName = "Outro conteúdo com o mesmo token"))
            fail("A reused token with different content must be an explicit conflict")
        } catch (_: EquipmentIdempotencyConflictException) {
            Unit
        }

        try {
            repository.create(
                validated(
                    input.copy(
                        creationToken = "different-request-id",
                        displayName = "  MESA TRANSMISSÃO ",
                        manufacturer = "márca",
                        model = " modelo  1 ",
                    ),
                ),
            )
            fail("Visual duplicate must be rejected")
        } catch (_: EquipmentDuplicateException) {
            Unit
        }
    }

    @Test
    fun twoDraftsFromSameRevisionYieldOneUpdateAndOneConflictWithFixedClock() = runTest {
        val database = Room.inMemoryDatabaseBuilder(context, ChurchSoundDatabase::class.java)
            .allowMainThreadQueries().build().also(openDatabases::add)
        val repository = EquipmentRepositoryImpl(database.equipmentDao(), clock = { 7_000L })
        repository.initialize()
        val original = validated(
            EquipmentFormInput(
                creationToken = "device-optimistic-lock",
                displayName = "Original no aparelho",
            ),
        )
        repository.create(original)
        val revision = requireNotNull(repository.observe("device-optimistic-lock").first()).updatedAtEpochMillis
        val outcomes = coroutineScope {
            listOf("Edição A", "Edição B").map { name ->
                async {
                    runCatching {
                        repository.update(
                            "device-optimistic-lock",
                            original.copy(displayName = name, expectedUpdatedAtEpochMillis = revision),
                        )
                    }
                }
            }.awaitAll()
        }
        assertEquals(1, outcomes.count { it.isSuccess })
        assertEquals(1, outcomes.count { it.exceptionOrNull() is EquipmentConflictException })
        assertTrue(
            requireNotNull(repository.observe("device-optimistic-lock").first()).updatedAtEpochMillis > revision,
        )
    }

    @Test
    fun hundredConcurrentCreatesKeepUniqueOrderAndRemainMutable() = runTest {
        val database = Room.inMemoryDatabaseBuilder(context, ChurchSoundDatabase::class.java)
            .allowMainThreadQueries().build().also(openDatabases::add)
        val repository = EquipmentRepositoryImpl(database.equipmentDao(), clock = { 6_000L })
        repository.initialize()

        val elapsed = kotlin.system.measureTimeMillis {
            coroutineScope {
                (1..100).map { index ->
                    async {
                        repository.create(
                            validated(
                                EquipmentFormInput(
                                    creationToken = "device-performance-$index",
                                    displayName = "Equipamento real $index",
                                    model = "M$index",
                                ),
                            ),
                        )
                    }
                }.awaitAll()
            }
        }
        val created = repository.observeActive().first().filter { it.id.startsWith("device-performance-") }
        assertEquals(100, created.size)
        assertEquals(100, created.map { it.sortOrder }.distinct().size)
        assertTrue("100 creates took ${elapsed}ms", elapsed < 15_000L)
        val last = created.maxBy { it.sortOrder }
        repository.archive(last.id)
        assertNotNull(repository.observeArchived().first().firstOrNull { it.id == last.id })
        repository.restore(last.id)
        assertNotNull(repository.observeActive().first().firstOrNull { it.id == last.id })
    }

    @Test
    fun migrationOneToTwoPreservesCollisionsCanonicalizesAndReopensRoom() = runTest {
        val name = "photo01-migration-${System.nanoTime()}.db"
        databaseNames += name
        migrationHelper.createDatabase(name, 1).apply {
            insertVersionOneFixtures(this)
            close()
        }
        val migrated = migrationHelper.runMigrationsAndValidate(
            name,
            4,
            true,
            ChurchSoundDatabase.MIGRATION_1_2,
            ChurchSoundDatabase.MIGRATION_2_3,
            ChurchSoundDatabase.MIGRATION_3_4,
        )
        assertMigratedLegacyRows(migrated)
        migrated.close()

        val reopened = Room.databaseBuilder(context, ChurchSoundDatabase::class.java, name)
            .addMigrations(
                ChurchSoundDatabase.MIGRATION_1_2,
                ChurchSoundDatabase.MIGRATION_2_3,
                ChurchSoundDatabase.MIGRATION_3_4,
            )
            .build()
            .also(openDatabases::add)
        assertMigratedLegacyRows(reopened.openHelper.writableDatabase)

        val repository = EquipmentRepositoryImpl(reopened.equipmentDao(), clock = { 10_000L })
        repository.initialize()
        val legacyDuplicate = requireNotNull(repository.observe("legacy-duplicate").first())
        repository.update(
            legacyDuplicate.id,
            validated(
                EquipmentFormInput(
                    id = legacyDuplicate.id,
                    type = EquipmentType.MIXER,
                    displayName = "Mesa Legada",
                    manufacturer = "AMW",
                    model = "M12",
                    notes = "Nota editada após migração",
                    expectedUpdatedAtEpochMillis = legacyDuplicate.updatedAtEpochMillis,
                ),
            ),
        )
        assertEquals(
            "Nota editada após migração",
            repository.observe("legacy-duplicate").first()?.notes,
        )

        val editedDuplicate = requireNotNull(repository.observe("legacy-duplicate").first())
        try {
            repository.update(
                editedDuplicate.id,
                validated(
                    EquipmentFormInput(
                        id = editedDuplicate.id,
                        type = EquipmentType.MIXER,
                        displayName = "Mesa",
                        manufacturer = "AMW",
                        model = "M12",
                        expectedUpdatedAtEpochMillis = editedDuplicate.updatedAtEpochMillis,
                    ),
                ),
            )
            fail("A migrated alias must not move onto an occupied canonical identity")
        } catch (_: EquipmentDuplicateException) {
            Unit
        }

        val canonicalLegacy = requireNotNull(repository.observe("legacy-equipment").first())
        repository.update(
            canonicalLegacy.id,
            validated(
                EquipmentFormInput(
                    id = canonicalLegacy.id,
                    type = EquipmentType.MIXER,
                    displayName = "Mesa Movida",
                    manufacturer = "AMW",
                    model = "M12",
                    expectedUpdatedAtEpochMillis = canonicalLegacy.updatedAtEpochMillis,
                ),
            ),
        )
        try {
            repository.create(
                validated(
                    EquipmentFormInput(
                        creationToken = "new-legacy-duplicate",
                        type = EquipmentType.MIXER,
                        displayName = "Mesa Legada",
                        manufacturer = "AMW",
                        model = "M12",
                    ),
                ),
            )
            fail("A canonical create must still detect a migrated alias")
        } catch (_: EquipmentDuplicateException) {
            Unit
        }

        val aliasKeyBeforeReopen = identityKey(reopened.openHelper.writableDatabase, "legacy-duplicate")
        assertTrue(aliasKeyBeforeReopen.contains("|#legacy-duplicate:"))
        reopened.close()
        openDatabases.remove(reopened)
        val reopenedAgain = Room.databaseBuilder(context, ChurchSoundDatabase::class.java, name)
            .addMigrations(
                ChurchSoundDatabase.MIGRATION_1_2,
                ChurchSoundDatabase.MIGRATION_2_3,
                ChurchSoundDatabase.MIGRATION_3_4,
            )
            .build()
            .also(openDatabases::add)
        assertEquals(aliasKeyBeforeReopen, identityKey(reopenedAgain.openHelper.writableDatabase, "legacy-duplicate"))
        assertEquals(
            "Nota editada após migração",
            EquipmentRepositoryImpl(reopenedAgain.equipmentDao()).observe("legacy-duplicate").first()?.notes,
        )
    }

    @Test
    fun migrationTwoToThreeRekeysDelimiterFieldsAndCompatibilityUnicodeWithoutLoss() {
        val name = "photo01-migration-v2-${System.nanoTime()}.db"
        databaseNames += name
        migrationHelper.createDatabase(name, 2).apply {
            insertVersionTwoUnicodeFixtures(this)
            close()
        }
        val migrated = migrationHelper.runMigrationsAndValidate(
            name,
            3,
            true,
            ChurchSoundDatabase.MIGRATION_2_3,
        )
        val canonicalMesa = EquipmentIdentity.canonicalKey("MIXER", "A|B", "C", "Mesa")
        migrated.query("SELECT id, identityKey FROM equipment ORDER BY sortOrder").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("v2-fullwidth", cursor.getString(0))
            assertEquals(canonicalMesa, cursor.getString(1))
            assertTrue(cursor.moveToNext())
            assertEquals("v2-ascii", cursor.getString(0))
            assertTrue(cursor.getString(1).startsWith("$canonicalMesa|#legacy-duplicate:"))
        }
        migrated.close()
    }

    private fun validated(input: EquipmentFormInput) = requireNotNull(EquipmentValidator.validate(input).value)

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
            assertEquals("legacy-equipment", rows[0].first)
            val canonicalMesa = EquipmentIdentity.canonicalKey("MIXER", "AMW", "M12", "Mesa Legada")
            assertEquals(canonicalMesa, rows[0].second)
            assertEquals("legacy-duplicate", rows[1].first)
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

    private fun identityKey(database: SupportSQLiteDatabase, id: String): String =
        database.query("SELECT identityKey FROM equipment WHERE id = ?", arrayOf(id)).use { cursor ->
            assertTrue(cursor.moveToFirst())
            cursor.getString(0)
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
