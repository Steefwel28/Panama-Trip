package com.panamatrip.app.domain.currency

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppCurrencyTest {

    @Test
    fun `USD es la moneda base con paridad 1 a 1`() {
        assertTrue(AppCurrency.USD.isBaseCurrency)
        assertEquals(25.50, AppCurrency.USD.convertUsdCents(2_550), 0.001)
        assertEquals("$25.50", AppCurrency.USD.formatConvertedFromUsdCents(2_550))
        assertEquals("1 USD = 1.00 PAB", AppCurrency.USD.referenceRateLabel())
    }

    @Test
    fun `convierte y formatea monedas de turistas sin conexion`() {
        assertFalse(AppCurrency.EUR.isBaseCurrency)
        assertEquals("€9.20", AppCurrency.EUR.formatConvertedFromUsdCents(1_000))
        assertEquals("MX$202.00", AppCurrency.MXN.formatConvertedFromUsdCents(1_000))
        assertEquals("COP$43,500", AppCurrency.COP.formatConvertedFromUsdCents(1_000))
        assertEquals("£7.90", AppCurrency.GBP.formatConvertedFromUsdCents(1_000))
    }

    @Test
    fun `fromStorage cae de forma segura a USD ante valores nulos o desconocidos`() {
        assertEquals(AppCurrency.USD, AppCurrency.fromStorage(null))
        assertEquals(AppCurrency.USD, AppCurrency.fromStorage("INVALID"))
        assertEquals(AppCurrency.BRL, AppCurrency.fromStorage("BRL"))
        assertEquals(AppCurrency.CAD, AppCurrency.fromStorage("CAD"))
    }
}
