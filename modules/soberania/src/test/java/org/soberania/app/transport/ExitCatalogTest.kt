package org.soberania.app.transport

import org.junit.Assert.*
import org.junit.Test

class ExitCatalogTest {
    @Test fun emptyCatalogDoesNotInventLocations() {
        assertTrue(ExitCatalog(emptyList()).countries().isEmpty())
    }
    @Test fun selectionIsExplicitAndCountryFiltered() {
        val catalog = ExitCatalog(listOf(ExitLocation("test_a","BR","Fixture A"),ExitLocation("test_b","CH","Fixture B")))
        assertEquals(listOf("BR","CH"),catalog.countries())
        assertEquals(listOf("test_b"),catalog.inCountry("CH").map { it.id })
        assertEquals("BR",catalog.requireSelection("test_a").countryCode)
        assertTrue(catalog.inCountry("XX").isEmpty())
    }
    @Test(expected=IllegalArgumentException::class)
    fun missingProfileIsNotReplacedAutomatically() {
        ExitCatalog(emptyList()).requireSelection("test_a")
    }
    @Test(expected=IllegalArgumentException::class)
    fun duplicateIdsRejected() {
        ExitCatalog(listOf(ExitLocation("a","BR","A"),ExitLocation("a","CH","B")))
    }
}
