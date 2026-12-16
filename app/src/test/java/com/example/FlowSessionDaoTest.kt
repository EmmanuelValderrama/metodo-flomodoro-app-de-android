package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.FlowDatabase
import com.example.data.local.FlowSessionDao
import com.example.data.local.FlowSessionEntity
import com.example.data.local.SyncStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FlowSessionDaoTest {

    private lateinit var database: FlowDatabase
    private lateinit var dao: FlowSessionDao

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, FlowDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = database.flowSessionDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `observeActiveSessionsForUser scopes by userId plus guest rows excludes PENDING_DELETE and sorts DESC`() = runBlocking {
        val guestOlder = sampleEntity(remoteId = "r1", ownerUserId = "", endedAtMillis = 1_000L)
        val aliceNewer = sampleEntity(remoteId = "r2", ownerUserId = "alice", endedAtMillis = 3_000L)
        val aliceDeleted = sampleEntity(
            remoteId = "r3",
            ownerUserId = "alice",
            syncStatus = SyncStatus.PENDING_DELETE,
            endedAtMillis = 4_000L,
        )
        val bobRow = sampleEntity(remoteId = "r4", ownerUserId = "bob", endedAtMillis = 2_000L)

        dao.insertSession(guestOlder)
        dao.insertSession(aliceNewer)
        dao.insertSession(aliceDeleted)
        dao.insertSession(bobRow)

        val aliceVisible = dao.observeActiveSessionsForUser("alice").first()
        assertEquals(listOf("r2", "r1"), aliceVisible.map { it.remoteId })

        val allNonDeleted = dao.observeAllSessions().first()
        assertEquals(listOf("r2", "r4", "r1"), allNonDeleted.map { it.remoteId })
    }

    @Test
    fun `claimGuestSessions getSessionsNeedingSync and markSyncState manage sync lifecycle`() = runBlocking {
        val guestId = dao.insertSession(sampleEntity(remoteId = "g1", ownerUserId = "", endedAtMillis = 1_000L))
        val syncedId = dao.insertSession(
            sampleEntity(remoteId = "a1", ownerUserId = "alice", syncStatus = SyncStatus.SYNCED, endedAtMillis = 2_000L),
        )
        dao.insertSession(sampleEntity(remoteId = "b1", ownerUserId = "bob", endedAtMillis = 3_000L))

        dao.claimGuestSessions("alice")
        val aliceRows = dao.getAllSessionsForOwner("alice")
        assertEquals(2, aliceRows.size)
        assertEquals("bob", dao.getSessionByRemoteId("b1")?.ownerUserId)

        val needingSync = dao.getSessionsNeedingSync("alice")
        assertEquals(listOf(guestId), needingSync.map { it.id })

        dao.markSyncState(guestId, "alice", SyncStatus.SYNCED)
        assertEquals(emptyList<FlowSessionEntity>(), dao.getSessionsNeedingSync("alice"))
        assertNotNull(dao.getSessionById(syncedId))
    }

    @Test
    fun `updateActualBreakPendingSync and byRemoteId preserve upload or delete states and mark synced rows`() = runBlocking {
        val pendingUploadId = dao.insertSession(
            sampleEntity(remoteId = "u1", ownerUserId = "alice", syncStatus = SyncStatus.PENDING_UPLOAD),
        )
        val syncedId = dao.insertSession(
            sampleEntity(remoteId = "u2", ownerUserId = "alice", syncStatus = SyncStatus.SYNCED),
        )
        val pendingDeleteId = dao.insertSession(
            sampleEntity(remoteId = "u3", ownerUserId = "alice", syncStatus = SyncStatus.PENDING_DELETE),
        )

        dao.updateActualBreakPendingSync(pendingUploadId, 180L)
        dao.updateActualBreakPendingSyncByRemoteId("u2", 240L)
        dao.updateActualBreakPendingSync(pendingDeleteId, 60L)

        assertEquals(SyncStatus.PENDING_UPLOAD, dao.getSessionById(pendingUploadId)?.syncStatus)
        assertEquals(180L, dao.getSessionById(pendingUploadId)?.actualBreakSeconds)

        assertEquals(SyncStatus.PENDING_BREAK_UPDATE, dao.getSessionById(syncedId)?.syncStatus)
        assertEquals(240L, dao.getSessionById(syncedId)?.actualBreakSeconds)

        assertEquals(SyncStatus.PENDING_DELETE, dao.getSessionById(pendingDeleteId)?.syncStatus)
        assertEquals(60L, dao.getSessionById(pendingDeleteId)?.actualBreakSeconds)

        dao.assignRemoteId(syncedId, "u2_reassigned")
        assertNotNull(dao.getSessionByRemoteId("u2_reassigned"))

        dao.deleteSessionById(pendingUploadId)
        assertNull(dao.getSessionById(pendingUploadId))

        dao.clearAllSessions()
        assertEquals(emptyList<FlowSessionEntity>(), dao.observeAllSessions().first())
    }

    private fun sampleEntity(
        remoteId: String,
        ownerUserId: String,
        syncStatus: String = SyncStatus.PENDING_UPLOAD,
        endedAtMillis: Long = 10_000L,
    ): FlowSessionEntity = FlowSessionEntity(
        remoteId = remoteId,
        ownerUserId = ownerUserId,
        syncStatus = syncStatus,
        taskTitle = "Bloque $remoteId",
        category = "STUDY",
        subTag = "Lectura",
        startedAtMillis = endedAtMillis - 1_500_000L,
        endedAtMillis = endedAtMillis,
        focusSeconds = 1_500L,
        earnedBreakSeconds = 300L,
        actualBreakSeconds = 0L,
        breakRatioDivisor = 5,
        focusQuality = 4,
        distractionCount = 0,
        notes = "",
    )
}
