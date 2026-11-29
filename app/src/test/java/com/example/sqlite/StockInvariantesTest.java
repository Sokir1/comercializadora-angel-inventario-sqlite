package com.example.sqlite;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

/**
 * Invariantes del stock: nunca negativo, dentro del tope operativo y con el
 * aviso de reposición cuando el saldo es menor o igual al mínimo.
 */
public class StockInvariantesTest {

    @Test
    public void stockValidoAceptaLosLimites() {
        assertTrue(InventarioDominio.stockValido(0));
        assertTrue(InventarioDominio.stockValido(1));
        assertTrue(InventarioDominio.stockValido(InventarioDominio.STOCK_MAXIMO_GRAMOS));
        assertFalse(InventarioDominio.stockValido(-1));
        assertFalse(InventarioDominio.stockValido(InventarioDominio.STOCK_MAXIMO_GRAMOS + 1));
    }

    @Test
    public void aplicarDeltaSumaUnaEntrada() {
        assertEquals(7_500L, InventarioDominio.aplicarDelta(5_000, 2_500));
        assertEquals(1_500L, InventarioDominio.aplicarDelta(0, 1_500));
    }

    @Test
    public void aplicarDeltaRestaUnaSalida() {
        assertEquals(2_500L, InventarioDominio.aplicarDelta(5_000, -2_500));
        assertEquals(0L, InventarioDominio.aplicarDelta(1_500, -1_500));
    }

    @Test
    public void aplicarDeltaRechazaDejarStockNegativo() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> InventarioDominio.aplicarDelta(1_500, -2_000));
        assertEquals("El stock resultante está fuera de rango.", error.getMessage());
    }

    @Test
    public void aplicarDeltaRechazaCantidadCero() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> InventarioDominio.aplicarDelta(1_500, 0));
        assertEquals("La cantidad debe ser distinta de cero.", error.getMessage());
    }

    @Test
    public void aplicarDeltaRechazaSuperarElTope() {
        assertThrows(IllegalArgumentException.class,
                () -> InventarioDominio.aplicarDelta(InventarioDominio.STOCK_MAXIMO_GRAMOS, 1));
    }

    @Test
    public void aplicarDeltaRechazaDesbordamientoSinCrashear() {
        // Un delta absurdo no debe propagar ArithmeticException: la API pública
        // siempre falla con IllegalArgumentException y un mensaje de dominio.
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> InventarioDominio.aplicarDelta(1_000, Long.MAX_VALUE));
        assertEquals("El stock resultante está fuera de rango.", error.getMessage());
    }

    @Test
    public void aplicarDeltaRechazaUnStockActualInvalido() {
        assertThrows(IllegalArgumentException.class, () -> InventarioDominio.aplicarDelta(-1, 500));
        assertThrows(IllegalArgumentException.class,
                () -> InventarioDominio.aplicarDelta(InventarioDominio.STOCK_MAXIMO_GRAMOS + 1, 1));
    }

    @Test
    public void stockBajoEsInclusivoIgualQueLaConsultaSql() {
        assertTrue(InventarioDominio.stockBajo(5_000, 5_000));
        assertTrue(InventarioDominio.stockBajo(4_999, 5_000));
        assertFalse(InventarioDominio.stockBajo(5_001, 5_000));
    }

    @Test
    public void stockBajoRechazaValoresInvalidos() {
        assertThrows(IllegalArgumentException.class, () -> InventarioDominio.stockBajo(-1, 0));
        assertThrows(IllegalArgumentException.class, () -> InventarioDominio.stockBajo(0, -1));
    }
}
