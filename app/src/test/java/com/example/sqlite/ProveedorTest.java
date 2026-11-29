package com.example.sqlite;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Normalización de datos de proveedor usada por {@code ProveedoresActivity}.
 */
public class ProveedorTest {

    @Test
    public void normalizaRutConPuntosYGuion() {
        assertEquals("76123456-7", Proveedor.normalizarRut("76.123.456-7"));
    }

    @Test
    public void normalizaRutSinGuionAgregandoloAntesDelDigitoVerificador() {
        assertEquals("76123456-7", Proveedor.normalizarRut("761234567"));
        assertEquals("12345678-K", Proveedor.normalizarRut("12345678k"));
    }

    @Test
    public void normalizaRutConEspaciosExteriores() {
        assertEquals("76123456-7", Proveedor.normalizarRut(" 76.123.456-7 "));
    }

    @Test
    public void rechazaRutInvalidoONulo() {
        assertNull(Proveedor.normalizarRut(null));
        assertNull(Proveedor.normalizarRut(""));
        assertNull(Proveedor.normalizarRut("ABC"));
        assertNull(Proveedor.normalizarRut("123"));
        assertNull(Proveedor.normalizarRut("12345678-X"));
    }

    @Test
    public void telefonoValidoAceptaFormatosChilenos() {
        assertTrue(Proveedor.telefonoValido("+56 9 1234 5678"));
        assertTrue(Proveedor.telefonoValido("+56 2 2345 6789"));
        assertTrue(Proveedor.telefonoValido("(56) 9 1234 5678"));
        assertTrue(Proveedor.telefonoValido("12345678"));
        assertTrue(Proveedor.telefonoValido("1234-5678"));
    }

    @Test
    public void telefonoRechazaCadenasCortasONoNumericas() {
        assertFalse(Proveedor.telefonoValido(null));
        assertFalse(Proveedor.telefonoValido(""));
        assertFalse(Proveedor.telefonoValido("1234567"));
        assertFalse(Proveedor.telefonoValido("abc12345678"));
        assertFalse(Proveedor.telefonoValido("+56 9 1234 567a"));
    }
}
