package com.trastealabs.tiempo.data

import android.Manifest
import android.app.Application
import android.location.Location
import android.location.LocationManager
import android.os.SystemClock
import androidx.test.core.app.ApplicationProvider
import com.trastealabs.tiempo.domain.LatLon
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** 029: la ubicación con y sin los servicios de Google, siempre con tope. Posiciones inventadas. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class DeviceLocationSourceTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val manager = app.getSystemService(LocationManager::class.java)
    private val fromGoogle = LatLon(40.0, -3.0)
    private val fromAndroid = LatLon(41.0, -2.0)

    private class Finder(val get: suspend () -> LatLon?) : PositionFinder {
        var asked = 0
        override suspend fun current(maxAgeMs: Long): LatLon? { asked++; return get() }
        override suspend fun lastKnown(): LatLon? { asked++; return get() }
    }

    @Before fun setUp() = shadowOf(app).grantPermissions(Manifest.permission.ACCESS_COARSE_LOCATION)

    @Test fun `con los servicios de Google vale lo que digan, tambien que no hay posicion`() = runTest {
        val android = Finder { fromAndroid }
        assertEquals(fromGoogle, DeviceLocationSource(app, Finder { fromGoogle }, android).current(0))
        assertNull(DeviceLocationSource(app, Finder { null }, android).lastKnown())
        assertEquals(0, android.asked)
    }

    @Test fun `si los servicios de Google fallan contesta Android`() = runTest {
        val source = DeviceLocationSource(app, Finder { throw IllegalStateException("sin servicios") }, Finder { fromAndroid })
        assertEquals(fromAndroid, source.current(0))
        assertEquals(fromAndroid, source.lastKnown())
    }

    @Test fun `si fallan los dos no hay posicion y no lanza`() = runTest {
        val broken = Finder { throw SecurityException("no") }
        assertNull(DeviceLocationSource(app, broken, broken).current(0))
    }

    @Test fun `la ultima conocida tiene tope de 5 s`() = runTest {
        assertNull(DeviceLocationSource(app, Finder { awaitCancellation() }, Finder { fromAndroid }).lastKnown())
        assertEquals(5_000L, currentTime)
    }

    @Test fun `sin permiso no se pregunta a nadie`() = runTest {
        shadowOf(app).denyPermissions(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)
        val google = Finder { fromGoogle }
        assertNull(DeviceLocationSource(app, google, google).current(0))
        assertEquals(0, google.asked)
    }

    @Test fun `Android da la que ya tiene si es reciente, y nada con la ubicacion apagada`() = runTest {
        val shadow = shadowOf(manager)
        shadow.setProviderEnabled(LocationManager.NETWORK_PROVIDER, true)
        shadow.setLastKnownLocation(
            LocationManager.NETWORK_PROVIDER,
            Location(LocationManager.NETWORK_PROVIDER).apply {
                latitude = fromAndroid.lat
                longitude = fromAndroid.lon
                elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
            },
        )
        val finder = PlatformFinder(app)
        assertEquals(fromAndroid, finder.current(60_000))
        assertEquals(fromAndroid, finder.lastKnown())

        shadow.setProviderEnabled(LocationManager.NETWORK_PROVIDER, false)
        shadow.setProviderEnabled(LocationManager.FUSED_PROVIDER, false)
        assertNull(finder.current(60_000))
        shadow.setLocationEnabled(false)
        assertFalse(DeviceLocationSource(app).isEnabled())
    }
}
