package com.churchsoundai.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.churchsoundai.app.data.local.ChurchSoundDatabase
import com.churchsoundai.app.domain.model.EquipmentFormInput
import com.churchsoundai.app.domain.model.AmplificationMode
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
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EquipmentRepositoryInstrumentedTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val openDatabases = mutableListOf<ChurchSoundDatabase>()
    private val databaseNames = mutableListOf<String>()

    @After
    fun tearDown() {
        openDatabases.forEach(ChurchSoundDatabase::close)
        databaseNames.forEach(context::deleteDatabase)
    }

    @Test
    fun seedCreateEditArchiveUndoAndNoDuplicateSeedAreRealTransactions() = runTest {
        val database = Room.inMemoryDatabaseBuilder(context, ChurchSoundDatabase::class.java)
            .allowMainThreadQueries()
            .build()
            .also(openDatabases::add)
        var sequence = 0
        val repository = EquipmentRepositoryImpl(
            dao = database.equipmentDao(),
            clock = { 1_000L + sequence++ },
            idFactory = { "created-id" },
        )

        repository.initialize()
        repository.initialize()
        assertEquals(5, repository.observeActive().first().size)

        val draft = requireNotNull(
            EquipmentValidator.validate(
                EquipmentFormInput(
                    creationToken = "created-id",
                    type = EquipmentType.MIXER,
                    displayName = "Mesa auxiliar",
                    channels = "8",
                ),
            ).value,
        )
        assertEquals("created-id", repository.create(draft))
        assertEquals(6, repository.observeActive().first().size)

        val current = requireNotNull(repository.observe("created-id").first())
        val edited = draft.copy(
            displayName = "Mesa transmissão",
            expectedUpdatedAtEpochMillis = current.updatedAtEpochMillis,
        )
        repository.update("created-id", edited)
        assertEquals("Mesa transmissão", repository.observe("created-id").first()?.displayName)

        repository.archive("created-id")
        assertTrue(repository.observeActive().first().none { it.id == "created-id" })
        repository.restore("created-id")
        assertNotNull(repository.observeActive().first().firstOrNull { it.id == "created-id" })
    }

    @Test
    fun userEquipmentSurvivesDatabaseCloseAndReopen() = runTest {
        val name = "equipment-persistence-${System.nanoTime()}.db"
        databaseNames += name
        fun open() = Room.databaseBuilder(context, ChurchSoundDatabase::class.java, name).build()

        val firstDatabase = open().also(openDatabases::add)
        val firstRepository = EquipmentRepositoryImpl(
            dao = firstDatabase.equipmentDao(),
            clock = { 2_000L },
            idFactory = { "persistent-id" },
        )
        firstRepository.initialize()
        val draft = requireNotNull(
            EquipmentValidator.validate(
                EquipmentFormInput(creationToken = "persistent-id", displayName = "Mesa persistente"),
            ).value,
        )
        firstRepository.create(draft)
        firstDatabase.close()
        openDatabases.remove(firstDatabase)

        val reopened = open().also(openDatabases::add)
        val reopenedRepository = EquipmentRepositoryImpl(reopened.equipmentDao(), clock = { 3_000L })
        reopenedRepository.initialize()
        val values = reopenedRepository.observeActive().first()

        assertEquals(1, values.count { it.id == "persistent-id" })
        assertEquals("Mesa persistente", values.first { it.id == "persistent-id" }.displayName)
        assertEquals(6, values.size)
    }

    @Test
    fun createIsIdempotentAndBusinessDuplicatesAreRejected() = runTest {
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
        val draft = requireNotNull(EquipmentValidator.validate(input).value)

        repository.create(draft)
        val recreatedRepository = EquipmentRepositoryImpl(database.equipmentDao(), clock = { 5_000L })
        recreatedRepository.create(draft)
        assertEquals(1, repository.observeActive().first().count { it.id == "stable-request-id" })

        try {
            recreatedRepository.create(draft.copy(displayName = "Payload diferente"))
            fail("Same token with another payload must conflict")
        } catch (_: EquipmentIdempotencyConflictException) {
            Unit
        }

        val visuallySame = requireNotNull(
            EquipmentValidator.validate(
                input.copy(
                    creationToken = "another-request",
                    displayName = "  MESA TRANSMISSÃO ",
                    manufacturer = "márca",
                    model = " modelo  1 ",
                ),
            ).value,
        )
        try {
            repository.create(visuallySame)
            fail("Duplicate identity must be rejected")
        } catch (_: EquipmentDuplicateException) {
            Unit
        }
    }

    @Test
    fun fixedClockStillRejectsSecondDraftFromTheSameRevision() = runTest {
        val database = Room.inMemoryDatabaseBuilder(context, ChurchSoundDatabase::class.java)
            .allowMainThreadQueries().build().also(openDatabases::add)
        val repository = EquipmentRepositoryImpl(database.equipmentDao(), clock = { 7_000L })
        repository.initialize()
        val draft = requireNotNull(
            EquipmentValidator.validate(
                EquipmentFormInput(creationToken = "optimistic-lock", displayName = "Original"),
            ).value,
        )
        repository.create(draft)
        val revision = requireNotNull(repository.observe("optimistic-lock").first()).updatedAtEpochMillis
        val outcomes = coroutineScope {
            listOf("Edição A", "Edição B").map { displayName ->
                async {
                    runCatching {
                        repository.update(
                            "optimistic-lock",
                            draft.copy(
                                displayName = displayName,
                                expectedUpdatedAtEpochMillis = revision,
                            ),
                        )
                    }
                }
            }.awaitAll()
        }
        assertEquals(1, outcomes.count { it.isSuccess })
        assertEquals(1, outcomes.count { it.exceptionOrNull() is EquipmentConflictException })
        assertTrue(requireNotNull(repository.observe("optimistic-lock").first()).updatedAtEpochMillis > revision)
    }

    @Test
    fun concurrentCreatesHaveUniqueStableSortOrderAndHundredItemsRemainUsable() = runTest {
        val database = Room.inMemoryDatabaseBuilder(context, ChurchSoundDatabase::class.java)
            .allowMainThreadQueries().build().also(openDatabases::add)
        val repository = EquipmentRepositoryImpl(database.equipmentDao(), clock = { 6_000L })
        repository.initialize()

        val elapsed = kotlin.system.measureTimeMillis {
            coroutineScope {
                (1..100).map { index ->
                    async {
                        val draft = requireNotNull(
                            EquipmentValidator.validate(
                                EquipmentFormInput(
                                    creationToken = "performance-$index",
                                    displayName = "Equipamento $index",
                                    model = "M$index",
                                ),
                            ).value,
                        )
                        repository.create(draft)
                    }
                }.awaitAll()
            }
        }
        val created = repository.observeActive().first().filter { it.id.startsWith("performance-") }
        assertEquals(100, created.size)
        assertEquals(100, created.map { it.sortOrder }.distinct().size)
        assertTrue("100 creates took ${elapsed}ms", elapsed < 15_000L)

        val last = created.maxBy { it.sortOrder }
        repository.archive(last.id)
        assertTrue(repository.observeArchived().first().any { it.id == last.id })
        repository.restore(last.id)
        assertTrue(repository.observeActive().first().any { it.id == last.id })
    }

    @Test
    fun allFiveCategoriesRoundTripEveryVisibleAndHiddenField() = runTest {
        val database = Room.inMemoryDatabaseBuilder(context, ChurchSoundDatabase::class.java)
            .allowMainThreadQueries().build().also(openDatabases::add)
        var tick = 20_000L
        val repository = EquipmentRepositoryImpl(database.equipmentDao(), clock = { tick++ })
        repository.initialize()
        val inputs = listOf(
            EquipmentFormInput(
                creationToken = "roundtrip-mixer",
                type = EquipmentType.MIXER,
                displayName = "Mesa round-trip",
                channels = "24",
                connection = "USB-C",
                purpose = "FOH",
                notes = "Notas da mesa",
                imageUri = "content://test/mixer",
            ),
            EquipmentFormInput(
                creationToken = "roundtrip-eq",
                type = EquipmentType.EQUALIZER,
                displayName = "EQ round-trip",
                bands = "15",
                connection = "XLR",
                purpose = "PA",
            ),
            EquipmentFormInput(
                creationToken = "roundtrip-pa",
                type = EquipmentType.PA,
                displayName = "PA round-trip",
                amplificationMode = AmplificationMode.ACTIVE,
                frequencyStartHz = "60,5",
                frequencyEndHz = "18000",
                powerRmsW = "230,5",
                impedanceOhm = "8",
                horizontalCoverageDegrees = "60",
                verticalCoverageDegrees = "40",
                driverSizeInches = "12",
                purpose = "Principal",
            ),
            EquipmentFormInput(
                creationToken = "roundtrip-monitor",
                type = EquipmentType.MONITOR,
                displayName = "Monitor round-trip",
                amplificationMode = AmplificationMode.PASSIVE,
                frequencyStartHz = "80",
                frequencyEndHz = "16000",
                powerRmsW = "200",
                impedanceOhm = "8",
                driverSizeInches = "12",
            ),
            EquipmentFormInput(
                creationToken = "roundtrip-sub",
                type = EquipmentType.SUBWOOFER,
                displayName = "Sub round-trip",
                amplificationMode = AmplificationMode.ACTIVE,
                frequencyStartHz = "40",
                frequencyEndHz = "120",
                powerRmsW = "800",
                impedanceOhm = "4",
                driverSizeInches = "18",
            ),
        )

        inputs.forEach { input -> repository.create(requireNotNull(EquipmentValidator.validate(input).value)) }

        inputs.forEach { input ->
            val stored = requireNotNull(repository.observe(input.creationToken).first())
            val restored = EquipmentFormInput.from(stored)
            assertEquals(
                input.copy(id = null, expectedUpdatedAtEpochMillis = null, sortOrder = 0),
                restored.copy(id = null, expectedUpdatedAtEpochMillis = null, sortOrder = 0),
            )
        }
    }

    @Test
    fun exactRetryAfterCommittedUpdateIsIdempotentButDivergentStaleDraftConflicts() = runTest {
        val database = Room.inMemoryDatabaseBuilder(context, ChurchSoundDatabase::class.java)
            .allowMainThreadQueries().build().also(openDatabases::add)
        var tick = 30_000L
        val repository = EquipmentRepositoryImpl(database.equipmentDao(), clock = { tick++ })
        repository.initialize()
        val created = requireNotNull(
            EquipmentValidator.validate(
                EquipmentFormInput(creationToken = "retry-update", displayName = "Mesa original"),
            ).value,
        )
        repository.create(created)
        val revision = requireNotNull(repository.observe("retry-update").first()).updatedAtEpochMillis
        val committed = created.copy(
            displayName = "Mesa salva",
            notes = "Payload final",
            expectedUpdatedAtEpochMillis = revision,
        )

        repository.update("retry-update", committed)
        repository.update("retry-update", committed)
        assertEquals("Payload final", repository.observe("retry-update").first()?.notes)

        try {
            repository.update("retry-update", committed.copy(notes = "Outro payload"))
            fail("A divergent stale retry must conflict")
        } catch (_: EquipmentConflictException) {
            Unit
        }
    }
}
