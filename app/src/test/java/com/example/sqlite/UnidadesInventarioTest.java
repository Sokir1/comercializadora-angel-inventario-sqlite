package com.example.sqlite;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

/**
 * Unidades del inventario: kilogramos con hasta tres decimales se convierten a
 * gramos enteros y se vuelven a mostrar sin errores de coma flotante.
 */
public class UnidadesInventarioTest {

    @Test
    public void gramosConvierteKilogramosEnteros() {
        assertEquals(25_000L, InventarioDominio.gramos(25));
        assertEquals(0L, InventarioDominio.gramos(0));
        assertEquals(1_000_000_000_000L, InventarioDominio.gramos(1_000_000_000));
    }

    @Test
    public void gramosConservaHastaTresDecimales() {
        assertEquals(1L, InventarioDominio.gramos(0.001));
        assertEquals(7L, InventarioDominio.gramos(0.007));
        assertEquals(1_500L, InventarioDominio.gramos(1.5));
        assertEquals(2_675L, InventarioDominio.gramos(2.675));
        assertEquals(1_234L, InventarioDominio.gramos(1.234));
    }

    @Test
    public void gramosRedondeaArtefactosBinariosSinPerderElGramo() {
        // 2.675 * 1000 no es exactamente 2675 en binario; el redondeo debe dar 2675.
        assertEquals(2_675L, InventarioDominio.gramos(2.675));
        assertEquals(267_500L, InventarioDominio.gramos(267.5));
    }

    @Test
    public void gramosRechazaNegativos() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> InventarioDominio.gramos(-0.001));
        assertEquals("Use kilos positivos con hasta tres decimales (gramos).", error.getMessage());
    }

    @Test
    public void gramosRechazaPrecisionMayorQueUnGramo() {
        assertThrows(IllegalArgumentException.class, () -> InventarioDominio.gramos(1.2345));
        assertThrows(IllegalArgumentException.class, () -> InventarioDominio.gramos(0.0004));
    }

    @Test
    public void gramosRechazaValoresNoFinitos() {
        assertThrows(IllegalArgumentException.class, () -> InventarioDominio.gramos(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> InventarioDominio.gramos(Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> InventarioDominio.gramos(Double.NEGATIVE_INFINITY));
    }

    @Test
    public void gramosRechazaSobreElLimiteOperativo() {
        assertThrows(IllegalArgumentException.class, () -> InventarioDominio.gramos(1_000_000_001));
        assertThrows(IllegalArgumentException.class, () -> InventarioDominio.gramos(Double.MAX_VALUE));
    }

    @Test
    public void kilosConvierteGramosDeVueltaAInterfaz() {
        assertEquals(0.0, InventarioDominio.kilos(0), 0.0);
        assertEquals(0.001, InventarioDominio.kilos(1), 0.0);
        assertEquals(1.5, InventarioDominio.kilos(1_500), 0.0);
        assertEquals(1000.0, InventarioDominio.kilos(1_000_000), 0.0);
    }

    @Test
    public void kilosRechazaStockNegativo() {
        assertThrows(IllegalArgumentException.class, () -> InventarioDominio.kilos(-1));
    }

    @Test
    public void formatoGramosOmiteCerosSobrantes() {
        assertEquals("0", InventarioDominio.formatoGramos(0));
        assertEquals("1", InventarioDominio.formatoGramos(1_000));
        assertEquals("1000", InventarioDominio.formatoGramos(1_000_000));
        assertEquals("1,5", InventarioDominio.formatoGramos(1_500));
        assertEquals("1,25", InventarioDominio.formatoGramos(1_250));
        assertEquals("1,005", InventarioDominio.formatoGramos(1_005));
        assertEquals("0,999", InventarioDominio.formatoGramos(999));
        assertEquals("1,999", InventarioDominio.formatoGramos(1_999));
    }

    @Test
    public void formatoGramosConservaElSignoDeUnDelta() {
        assertEquals("-1,5", InventarioDominio.formatoGramos(-1_500));
        assertEquals("-0,001", InventarioDominio.formatoGramos(-1));
    }

    @Test
    public void formatoKgUsaComaYNoPierdeDecimales() {
        assertEquals("25", InventarioDominio.formatoKg(25));
        assertEquals("0", InventarioDominio.formatoKg(0));
        assertEquals("1,5", InventarioDominio.formatoKg(1.5));
        assertEquals("0,125", InventarioDominio.formatoKg(0.125));
        assertEquals("-2,5", InventarioDominio.formatoKg(-2.5));
    }
}
