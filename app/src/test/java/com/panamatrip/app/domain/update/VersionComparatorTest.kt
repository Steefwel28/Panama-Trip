package com.panamatrip.app.domain.update

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionComparatorTest {

    @Test
    fun `detecta version mayor contra la instalada`() {
        assertTrue(VersionComparator.isNewer("v0.7.0-alpha", "0.6.0-alpha"))
        assertTrue(VersionComparator.isNewer("0.10.0-alpha", "0.9.3-alpha"))
        assertTrue(VersionComparator.isNewer("0.7.1", "v0.7.0"))
    }

    @Test
    fun `la misma version no es nueva`() {
        assertFalse(VersionComparator.isNewer("v0.7.0-alpha", "0.7.0-alpha"))
        assertFalse(VersionComparator.isNewer("0.6.0-alpha", "v0.7.0-alpha"))
    }

    @Test
    fun `un release estable gana al pre-release de la misma version`() {
        assertTrue(VersionComparator.isNewer("0.7.0", "0.7.0-alpha"))
        assertFalse(VersionComparator.isNewer("0.7.0-alpha", "0.7.0"))
    }

    @Test
    fun `se ignora la v inicial y mayusculas`() {
        assertTrue(VersionComparator.isNewer("V0.8.0-alpha", "v0.7.0-alpha"))
        assertFalse(VersionComparator.isNewer("V0.7.0-ALPHA", "0.7.0-alpha"))
    }

    @Test
    fun `el cuarto segmento se ignora en la comparacion`() {
        assertFalse(VersionComparator.isNewer("0.7.0.1", "0.7"))
        assertFalse(VersionComparator.isNewer("0.7", "0.7.0"))
    }

    @Test
    fun `compara cortes alpha consecutivos limpiando v y sufijos`() {
        assertTrue(VersionComparator.isNewer("v0.12.3-alpha", "0.12.2-alpha"))
        assertTrue(VersionComparator.isNewer("0.12.2-alpha", "v0.12.1-alpha"))
        assertFalse(VersionComparator.isNewer("v0.12.3-alpha", "0.12.3-alpha"))
        assertFalse(VersionComparator.isNewer("0.12.1-alpha", "0.12.3-alpha"))
    }
}
