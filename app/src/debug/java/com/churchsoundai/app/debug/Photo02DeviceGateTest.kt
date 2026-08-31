package com.churchsoundai.app.debug

import android.content.Context
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.churchsoundai.app.data.EquipmentRepositoryImpl
import com.churchsoundai.app.data.EquipmentImagePermissionManager
import com.churchsoundai.app.data.OwnedImageGrant
import com.churchsoundai.app.data.local.ChurchSoundDatabase
import com.churchsoundai.app.domain.model.AmplificationMode
import com.churchsoundai.app.domain.model.EquipmentFormInput
import com.churchsoundai.app.domain.model.EquipmentType
import com.churchsoundai.app.domain.model.SpecificationKind
import com.churchsoundai.app.domain.repository.EquipmentConflictException
import com.churchsoundai.app.domain.repository.EquipmentDataIntegrityException
import com.churchsoundai.app.domain.repository.EquipmentDuplicateException
import com.churchsoundai.app.domain.validation.EquipmentValidator
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test

/** Same-APK proof for Foto 2 persistence, migration and recoverable failure contracts. */
class Photo02DeviceGateTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val databases = mutableListOf<ChurchSoundDatabase>()
    private val names = mutableListOf<String>()

    @get:Rule
    val migrationHelper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        ChurchSoundDatabase::class.java,
    )

    @After
    fun tearDown() {
        databases.forEach { runCatching { it.close() } }
        names.forEach(context::deleteDatabase)
    }

    @Test
    fun fiveCategoriesRoundTripAcrossCloseReopenAndExactRetryIsIdempotent() = runTest {
        val name = "photo02-roundtrip-${System.nanoTime()}.db"
        names += name
        var tick = 50_000L
        fun open() = Room.databaseBuilder(context, ChurchSoundDatabase::class.java, name)
            .addMigrations(
                ChurchSoundDatabase.MIGRATION_1_2,
                ChurchSoundDatabase.MIGRATION_2_3,
                ChurchSoundDatabase.MIGRATION_3_4,
            ).build()

        val first = open().also(databases::add)
        val repository = EquipmentRepositoryImpl(first.equipmentDao(), clock = { tick++ })
        repository.initialize()
        val inputs = categoryInputs()
        inputs.forEach { repository.create(validated(it)) }

        val current = requireNotNull(repository.observe("photo02-pa").first())
        val update = EquipmentFormInput.from(current).copy(
            notes = "Driver de titânio",
            expectedUpdatedAtEpochMillis = current.updatedAtEpochMillis,
        )
        repository.update(current.id, validated(update))
        repository.update(current.id, validated(update))
        try {
            repository.update(current.id, validated(update.copy(notes = "Payload divergente")))
            fail("Divergent stale update must conflict")
        } catch (_: EquipmentConflictException) {
            Unit
        }

        first.close()
        databases.remove(first)
        val reopened = open().also(databases::add)
        val restored = EquipmentRepositoryImpl(reopened.equipmentDao(), clock = { tick++ })
        inputs.forEach { source ->
            val equipment = requireNotNull(restored.observe(source.creationToken).first())
            val form = EquipmentFormInput.from(equipment)
            assertBusinessFormEquals(
                if (source.creationToken == "photo02-pa") source.copy(notes = "Driver de titânio") else source,
                form,
            )
            restored.update(
                equipment.id,
                validated(
                    form.copy(
                        purpose = "Uso editado ${source.type.name}",
                        notes = "Edição persistida ${source.type.name}",
                        expectedUpdatedAtEpochMillis = equipment.updatedAtEpochMillis,
                    ),
                ),
            )
        }
        reopened.close()
        databases.remove(reopened)
        val reopenedAgain = open().also(databases::add)
        val finalRepository = EquipmentRepositoryImpl(reopenedAgain.equipmentDao(), clock = { tick++ })
        inputs.forEach { source ->
            val form = EquipmentFormInput.from(requireNotNull(finalRepository.observe(source.creationToken).first()))
            assertBusinessFormEquals(
                source.copy(
                    purpose = "Uso editado ${source.type.name}",
                    notes = "Edição persistida ${source.type.name}",
                ),
                form,
            )
        }
    }

    @Test
    fun migrationThreeToFourKeepsHealthyRowsUsableAndConflictCanBeResolvedPermanently() = runTest {
        val name = "photo02-migration-${System.nanoTime()}.db"
        names += name
        migrationHelper.createDatabase(name, 3).apply {
            execSQL("INSERT INTO sound_systems VALUES('current-system','Meu Sistema',1,1)")
            execSQL(
                """
                INSERT INTO equipment VALUES(
                    'legacy-pa','current-system','PA','legacy-pa-key','PA','Oneal','OPB',1,'ACTIVE',
                    NULL,NULL,0,NULL,1,1
                )
                """.trimIndent(),
            )
            execSQL(
                """
                INSERT INTO equipment VALUES(
                    'healthy-mixer','current-system','MIXER','healthy-key','Mesa saudável',NULL,NULL,1,NULL,
                    NULL,NULL,1,NULL,1,1
                )
                """.trimIndent(),
            )
            execSQL("INSERT INTO equipment_specifications VALUES('a','legacy-pa','POWER_RMS',230,NULL,NULL,0)")
            execSQL("INSERT INTO equipment_specifications VALUES('b','legacy-pa','POWER_RMS',999,NULL,NULL,1)")
            execSQL("INSERT INTO equipment_specifications VALUES('c','legacy-pa','POWER_RMS',500,NULL,NULL,2)")
            close()
        }

        val migrated = migrationHelper.runMigrationsAndValidate(
            name,
            4,
            true,
            ChurchSoundDatabase.MIGRATION_3_4,
        )
        migrated.query("SELECT COUNT(*) FROM equipment_specifications WHERE equipmentId='legacy-pa'").use {
            assertTrue(it.moveToFirst())
            assertEquals(1, it.getInt(0))
        }
        migrated.query("SELECT COUNT(*) FROM equipment_specification_conflicts WHERE equipmentId='legacy-pa'").use {
            assertTrue(it.moveToFirst())
            assertEquals(2, it.getInt(0))
        }
        try {
            migrated.execSQL("INSERT INTO equipment_specifications VALUES('d','legacy-pa','POWER_RMS',400,NULL,NULL,3)")
            fail("Unique equipment/kind index must reject another value")
        } catch (_: Exception) {
            Unit
        }
        migrated.close()

        fun open() = Room.databaseBuilder(context, ChurchSoundDatabase::class.java, name)
            .addMigrations(ChurchSoundDatabase.MIGRATION_3_4).build()
        val first = open().also(databases::add)
        val repository = EquipmentRepositoryImpl(first.equipmentDao(), clock = { 9_000L })
        val all = repository.observeActive().first()
        assertTrue(all.any { it.id == "healthy-mixer" })
        val legacy = requireNotNull(all.firstOrNull { it.id == "legacy-pa" })
        assertEquals(2, legacy.specificationConflicts.size)
        repository.resolveSpecificationConflict("legacy-pa", SpecificationKind.POWER_RMS.name, "b")
        val resolved = requireNotNull(repository.observe("legacy-pa").first())
        assertTrue(resolved.specificationConflicts.isEmpty())
        assertEquals(999.0, resolved.specifications.single().numberValue ?: -1.0, 0.0)

        first.close()
        databases.remove(first)
        val reopened = open().also(databases::add)
        val afterReopen = requireNotNull(EquipmentRepositoryImpl(reopened.equipmentDao()).observe("legacy-pa").first())
        assertTrue(afterReopen.specificationConflicts.isEmpty())
        assertEquals(999.0, afterReopen.specifications.single().numberValue ?: -1.0, 0.0)
    }

    @Test
    fun imageGrantsAreReferenceCountedReleasedOnFailureAndStaleOrphansAreReconciled() = runTest {
        val database = Room.inMemoryDatabaseBuilder(context, ChurchSoundDatabase::class.java)
            .allowMainThreadQueries().build().also(databases::add)
        val permissions = FakeImagePermissionManager()
        var tick = 200_000_000L
        val repository = EquipmentRepositoryImpl(
            database.equipmentDao(),
            clock = { tick++ },
            imagePermissionManager = permissions,
        )
        repository.initialize()
        val shared = "content://photo02/shared"
        repository.create(validated(EquipmentFormInput(creationToken = "image-a", displayName = "Imagem A", imageUri = shared)))
        repository.create(validated(EquipmentFormInput(creationToken = "image-b", displayName = "Imagem B", imageUri = shared)))

        val first = requireNotNull(repository.observe("image-a").first())
        repository.update(
            first.id,
            validated(EquipmentFormInput.from(first).copy(imageUri = "content://photo02/new", expectedUpdatedAtEpochMillis = first.updatedAtEpochMillis)),
        )
        assertFalse(shared in permissions.released)
        val second = requireNotNull(repository.observe("image-b").first())
        repository.update(
            second.id,
            validated(EquipmentFormInput.from(second).copy(imageUri = null, expectedUpdatedAtEpochMillis = second.updatedAtEpochMillis)),
        )
        assertTrue(shared in permissions.released)

        try {
            repository.create(
                validated(
                    EquipmentFormInput(
                        creationToken = "image-duplicate",
                        displayName = "Imagem A",
                        imageUri = "content://photo02/failed",
                    ),
                ),
            )
            fail("Duplicate save must fail")
        } catch (_: EquipmentDuplicateException) {
            Unit
        }
        assertTrue("content://photo02/failed" in permissions.released)

        permissions.grants["content://photo02/stale-orphan"] = 0L
        EquipmentRepositoryImpl(
            database.equipmentDao(),
            clock = { 400_000_000L },
            imagePermissionManager = permissions,
        ).initialize()
        assertTrue("content://photo02/stale-orphan" in permissions.released)

        var current = requireNotNull(repository.observe("image-a").first())
        repeat(20) { index ->
            val next = "content://photo02/replacement-$index"
            repository.update(
                current.id,
                validated(EquipmentFormInput.from(current).copy(imageUri = next, expectedUpdatedAtEpochMillis = current.updatedAtEpochMillis)),
            )
            current = requireNotNull(repository.observe("image-a").first())
        }
        assertEquals(setOf(requireNotNull(current.imageUri)), permissions.grants.keys.filter { it.contains("replacement-") }.toSet())
    }

    @Test
    fun corruptPersistedEnumBecomesControlledDataIntegrityFailure() = runTest {
        val database = Room.inMemoryDatabaseBuilder(context, ChurchSoundDatabase::class.java)
            .allowMainThreadQueries().build().also(databases::add)
        database.openHelper.writableDatabase.execSQL(
            "INSERT INTO sound_systems VALUES('current-system','Meu Sistema',1,1)",
        )
        database.openHelper.writableDatabase.execSQL(
            """
            INSERT INTO equipment VALUES(
                'corrupt','current-system','UNKNOWN','corrupt-key','Corrompido',NULL,NULL,1,NULL,
                NULL,NULL,0,NULL,1,1
            )
            """.trimIndent(),
        )

        try {
            EquipmentRepositoryImpl(database.equipmentDao()).observe("corrupt").first()
            fail("Corrupt enum must not leak into the UI model")
        } catch (_: EquipmentDataIntegrityException) {
            Unit
        }
    }

    private fun validated(input: EquipmentFormInput) = requireNotNull(EquipmentValidator.validate(input).value)

    private fun assertBusinessFormEquals(expected: EquipmentFormInput, actual: EquipmentFormInput) {
        assertEquals(
            expected.copy(id = null, expectedUpdatedAtEpochMillis = null, sortOrder = 0),
            actual.copy(id = null, expectedUpdatedAtEpochMillis = null, sortOrder = 0),
        )
    }

    private fun categoryInputs() = listOf(
        EquipmentFormInput(
            creationToken = "photo02-mixer",
            type = EquipmentType.MIXER,
            displayName = "Mesa Foto 2",
            channels = "24",
            connection = "USB-C",
            purpose = "FOH",
            imageUri = "content://photo02/mixer",
        ),
        EquipmentFormInput(
            creationToken = "photo02-eq",
            type = EquipmentType.EQUALIZER,
            displayName = "EQ Foto 2",
            bands = "15",
            connection = "XLR",
        ),
        EquipmentFormInput(
            creationToken = "photo02-pa",
            type = EquipmentType.PA,
            displayName = "PA Foto 2",
            amplificationMode = AmplificationMode.ACTIVE_AND_PASSIVE,
            frequencyStartHz = "60,5",
            frequencyEndHz = "18000",
            powerRmsW = "230,5",
            impedanceOhm = "8",
            horizontalCoverageDegrees = "60",
            verticalCoverageDegrees = "40",
            driverSizeInches = "12",
        ),
        EquipmentFormInput(
            creationToken = "photo02-monitor",
            type = EquipmentType.MONITOR,
            displayName = "Monitor Foto 2",
            amplificationMode = AmplificationMode.PASSIVE,
            frequencyStartHz = "80",
            frequencyEndHz = "16000",
            powerRmsW = "200",
            impedanceOhm = "8",
            driverSizeInches = "12",
        ),
        EquipmentFormInput(
            creationToken = "photo02-sub",
            type = EquipmentType.SUBWOOFER,
            displayName = "Sub Foto 2",
            amplificationMode = AmplificationMode.ACTIVE,
            frequencyStartHz = "40",
            frequencyEndHz = "120",
            powerRmsW = "800",
            impedanceOhm = "4",
            driverSizeInches = "18",
        ),
    )
}

private class FakeImagePermissionManager : EquipmentImagePermissionManager {
    val grants = linkedMapOf<String, Long>()
    val released = mutableListOf<String>()

    override fun acquire(uri: String, acquiredAtEpochMillis: Long): Boolean {
        grants[uri] = acquiredAtEpochMillis
        return true
    }

    override fun release(uri: String) {
        grants.remove(uri)
        released += uri
    }

    override fun ownedGrants(): List<OwnedImageGrant> = grants.map { OwnedImageGrant(it.key, it.value) }
}
