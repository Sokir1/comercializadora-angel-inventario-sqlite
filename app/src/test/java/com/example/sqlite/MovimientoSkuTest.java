package com.example.sqlite;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

/**
 * Validación de movimientos de bodega y de la identidad de un producto.
 * El SKU se compara como lo hace SQLite con {@code COLLATE NOCASE}: sin
 * distinguir mayúsculas.
 */
public class MovimientoSkuTest {

    private static final Long PROVEEDOR = 7L;

    @Test
    public void soloEntradaYSalidaSonRegistrables() {
        assertTrue(InventarioDominio.esTipoRegistrable(InventarioDominio.TIPO_ENTRADA));
        assertTrue(InventarioDominio.esTipoRegistrable(InventarioDominio.TIPO_SALIDA));
        assertFalse(InventarioDominio.esTipoRegistrable("INICIAL"));
        assertFalse(InventarioDominio.esTipoRegistrable("entrada"));
        assertFalse(InventarioDominio.esTipoRegistrable(null));
    }

    @Test
    public void deltaDeEntradaEsPositivoYElDeSalidaNegativo() {
        assertEquals(1_500L, InventarioDominio.deltaGramos(InventarioDominio.TIPO_ENTRADA, 1_500));
        assertEquals(-1_500L, InventarioDominio.deltaGramos(InventarioDominio.TIPO_SALIDA, 1_500));
    }

    @Test
    public void deltaRechazaCantidadNoPositiva() {
        assertThrows(IllegalArgumentException.class,
                () -> InventarioDominio.deltaGramos(InventarioDominio.TIPO_ENTRADA, 0));
        assertThrows(IllegalArgumentException.class,
                () -> InventarioDominio.deltaGramos(InventarioDominio.TIPO_SALIDA, -1));
    }

    @Test
    public void deltaRechazaElTipoInicialDelHistorial() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> InventarioDominio.deltaGramos("INICIAL", 1_000));
        assertEquals("Tipo de movimiento inválido: use ENTRADA o SALIDA.", error.getMessage());
    }

    @Test
    public void movimientoDeEntradaAdmiteProveedorOpcional() {
        InventarioDominio.validarMovimiento(InventarioDominio.TIPO_ENTRADA, 1_000, "Compra", PROVEEDOR);
        InventarioDominio.validarMovimiento(InventarioDominio.TIPO_ENTRADA, 1_000, "Ajuste", null);
    }

    @Test
    public void movimientoDeSalidaNoAdmiteProveedor() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> InventarioDominio.validarMovimiento(InventarioDominio.TIPO_SALIDA, 1_000, "Venta", PROVEEDOR));
        assertEquals("Proveedor solo en entradas.", error.getMessage());
    }

    @Test
    public void movimientoDeSalidaValidoSinProveedor() {
        InventarioDominio.validarMovimiento(InventarioDominio.TIPO_SALIDA, 250, "Merma", null);
    }

    @Test
    public void movimientoRechazaMotivoVacioONulo() {
        for (String motivo : Arrays.asList(null, "", "   ")) {
            IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                    () -> InventarioDominio.validarMovimiento(InventarioDominio.TIPO_ENTRADA, 1_000, motivo, null));
            assertEquals("Indique tipo, cantidad mayor a cero y motivo.", error.getMessage());
        }
    }

    @Test
    public void movimientoRechazaCantidadCeroOTipoInvalido() {
        assertThrows(IllegalArgumentException.class,
                () -> InventarioDominio.validarMovimiento(InventarioDominio.TIPO_ENTRADA, 0, "Compra", null));
        assertThrows(IllegalArgumentException.class,
                () -> InventarioDominio.validarMovimiento("INICIAL", 1_000, "Carga inicial", null));
    }

    @Test
    public void claveSkuQuitaEspaciosYNormalizaMayusculas() {
        assertEquals("LEG-000001", InventarioDominio.claveSku("  leg-000001 "));
        assertEquals("ABC", InventarioDominio.claveSku("abc"));
        assertEquals("", InventarioDominio.claveSku(null));
        assertEquals("", InventarioDominio.claveSku("   "));
    }

    @Test
    public void skuValidoSoloExigeTextoNoVacio() {
        assertTrue(InventarioDominio.skuValido("LEG-000001"));
        assertTrue(InventarioDominio.skuValido(" abc "));
        assertFalse(InventarioDominio.skuValido(null));
        assertFalse(InventarioDominio.skuValido("   "));
    }

    @Test
    public void skuRepetidoIgnoraMayusculasYEspacios() {
        assertTrue(InventarioDominio.skuRepetido("leg-000001", Arrays.asList("LEG-000001"), null));
        assertTrue(InventarioDominio.skuRepetido(" LEG-000001 ", Arrays.asList("leg-000001"), null));
        assertTrue(InventarioDominio.skuRepetido("Leg-000001", Arrays.asList("LEG-000002", "LEG-000001"), null));
    }

    @Test
    public void skuRepetidoNoConfundeCodigosDistintos() {
        assertFalse(InventarioDominio.skuRepetido("LEG-000003", Arrays.asList("LEG-000001", "LEG-000002"), null));
        assertFalse(InventarioDominio.skuRepetido("", Arrays.asList("LEG-000001"), null));
        assertFalse(InventarioDominio.skuRepetido("LEG-000001", Collections.emptyList(), null));
    }

    @Test
    public void skuRepetidoExcluyeElPropioRegistroAlEditar() {
        assertFalse(InventarioDominio.skuRepetido(" abc ", Arrays.asList("ABC", "DEF"), "abc"));
        assertTrue(InventarioDominio.skuRepetido(" abc ", Arrays.asList("ABC", "DEF"), "def"));
    }

    @Test
    public void skuRepetidoSaltaLosRegistrosSinSku() {
        assertFalse(InventarioDominio.skuRepetido("LEG-000001", Arrays.asList(null, "", "  "), null));
        assertTrue(InventarioDominio.skuRepetido("LEG-000001", Arrays.asList(null, "leg-000001"), null));
    }

    @Test
    public void validarIdentidadExigeSkuYNombre() {
        InventarioDominio.validarIdentidad("LEG-000001", "Almendras");
        assertThrows(IllegalArgumentException.class, () -> InventarioDominio.validarIdentidad(null, "Almendras"));
        assertThrows(IllegalArgumentException.class, () -> InventarioDominio.validarIdentidad("  ", "Almendras"));
        assertThrows(IllegalArgumentException.class, () -> InventarioDominio.validarIdentidad("LEG-000001", null));
        assertThrows(IllegalArgumentException.class, () -> InventarioDominio.validarIdentidad("LEG-000001", "   "));
    }
}
