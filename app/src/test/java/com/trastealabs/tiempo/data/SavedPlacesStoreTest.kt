package com.trastealabs.tiempo.data

import com.trastealabs.tiempo.domain.LatLon
import com.trastealabs.tiempo.domain.SavedPlace
import com.trastealabs.tiempo.domain.SavedPlaces
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** `saved_places.json` (006). */
class SavedPlacesStoreTest {
    @get:Rule val tmp = TemporaryFolder()

    private val list = SavedPlaces(
        listOf(
            SavedPlace("p1000", "Villa Ejemplo", "Provincia Ejemplo", "ES", LatLon(40.0, -3.0), 1L),
            SavedPlace("p2000", "Ciudad Lejana", "Región Lejana", "AR", LatLon(-31.4, -64.18), 2L),
        ),
    )

    @Test fun `ida y vuelta conserva la lista y su orden`() = runTest {
        val file = tmp.newFolder().resolve("saved_places.json")
        SavedPlacesStore(file).write(list)
        assertEquals(list, SavedPlacesStore(file).read())
    }

    @Test fun `sin fichero la lista esta vacia`() = runTest {
        assertEquals(SavedPlaces(), SavedPlacesStore(tmp.newFolder().resolve("saved_places.json")).read())
    }

    @Test fun `un fichero roto da la lista vacia`() = runTest {
        val file = tmp.newFolder().resolve("saved_places.json")
        SavedPlacesStore(file).write(list)
        file.writeText(file.readText().take(40))
        assertEquals(SavedPlaces(), SavedPlacesStore(file).read())
    }

    @Test fun `un fichero que no se pudo leer no se pisa al escribir (024)`() = runTest {
        val file = tmp.newFolder().resolve("saved_places.json")
        SavedPlacesStore(file).write(list)
        val broken = file.readText().take(40)
        file.writeText(broken)
        val store = SavedPlacesStore(file)

        assertEquals(SavedPlaces(), store.read())
        assertNull(store.readOrNull())
        try {
            store.write(SavedPlaces(listOf(list.places.first())))
            fail("no debía escribir encima")
        } catch (e: UnreadableSavedPlaces) {
            // lo esperado
        }
        assertEquals(broken, file.readText())
    }

    @Test fun `un fallo al leer no se queda en memoria y la siguiente lectura vuelve al disco (024)`() = runTest {
        val file = tmp.newFolder().resolve("saved_places.json")
        SavedPlacesStore(file).write(list)
        val good = file.readText()
        file.writeText("{")
        val store = SavedPlacesStore(file)
        assertNull(store.readOrNull())

        file.writeText(good) // el disco vuelve a responder
        assertEquals(list, store.read())
        store.write(SavedPlaces(list.places + list.places.first().copy(id = "p3000")))
        assertEquals(3, SavedPlacesStore(file).read().places.size)
    }

    @Test fun `escribir no deja ficheros temporales`() = runTest {
        val dir = tmp.newFolder()
        SavedPlacesStore(dir.resolve("saved_places.json")).write(list)
        assertEquals(listOf("saved_places.json"), dir.list()!!.toList())
    }
}
