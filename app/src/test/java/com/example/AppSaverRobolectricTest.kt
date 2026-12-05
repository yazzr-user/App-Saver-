package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.db.AppSaverDatabase
import com.example.data.db.ObservedProcessState
import com.example.data.db.ProtectedAppEntity
import com.example.data.db.ProtectionEventEntity
import com.example.data.db.ProtectionEventType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppSaverRobolectricTest {

    private lateinit var db: AppSaverDatabase

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppSaverDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `protected game persists and tracks background state without clearing data`() = runTest {
        val dao = db.appSaverDao()
        val freeFire = ProtectedAppEntity(
            packageName = "com.dts.freefireth",
            appName = "Free Fire",
            isGame = true,
            isProtected = true,
            preserveSession = true,
            lastKnownState = ObservedProcessState.FOREGROUND
        )
        dao.upsertProtectedApp(freeFire)

        val active = dao.getActiveProtectedApps()
        assertEquals(1, active.size)
        assertEquals("Free Fire", active.first().appName)
        assertTrue(active.first().isGame)

        dao.updateProtectedApp(
            freeFire.copy(lastKnownState = ObservedProcessState.BACKGROUND_ALIVE)
        )
        val updated = dao.getProtectedApp("com.dts.freefireth")
        assertNotNull(updated)
        assertEquals(ObservedProcessState.BACKGROUND_ALIVE, updated?.lastKnownState)
    }

    @Test
    fun `protection and termination events log with ram and battery telemetry`() = runTest {
        val dao = db.appSaverDao()
        dao.insertEvent(
            ProtectionEventEntity(
                packageName = "com.dts.freefireth",
                appName = "Free Fire",
                eventType = ProtectionEventType.GAME_BACKGROUND_DETECTED,
                details = "Game moved to background — keeping process untouched",
                ramFreeMb = 2400L,
                batteryPercent = 82
            )
        )

        val events = dao.observeRecentEvents().first()
        assertEquals(1, events.size)
        assertEquals(ProtectionEventType.GAME_BACKGROUND_DETECTED, events.first().eventType)
        assertEquals(2400L, events.first().ramFreeMb)
        assertEquals(82, events.first().batteryPercent)
    }
}
