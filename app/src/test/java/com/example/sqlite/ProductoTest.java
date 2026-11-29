package com.example.sqlite;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Modelo {@link Producto}: aviso de stock bajo y formatos que ve el usuario.
 */
public class ProductoTest {

    private static Producto producto(double stock, double minimo) {
        Producto p = new Producto();
        p.stock = stock;
        p.stockMinimo = minimo;
        return p;
    }

    @Test
    public void productoNuevoNaceConStockBajo() {
        assertTrue(producto(0, 0).stockBajo());
    }

    @Test
    public void stockIgualAlMinimoAvisaReposicion() {
        assertTrue(producto(5, 5).stockBajo());
    }

    @Test
    public void stockDebajoDelMinimoAvisaReposicion() {
        assertTrue(producto(4.999, 5).stockBajo());
    }

    @Test
    public void stockSobreElMinimoNoAvisa() {
        assertFalse(producto(5.001, 5).stockBajo());
        assertFalse(producto(25, 5).stockBajo());
    }

    @Test
    public void formatoKgMuestraEnterosSinDecimales() {
        assertEquals("25", Producto.formatoKg(25));
        assertEquals("0", Producto.formatoKg(0));
        assertEquals("1000", Producto.formatoKg(1000));
    }

    @Test
    public void formatoKgUsaComaComoLaInterfaz() {
        assertEquals("1,5", Producto.formatoKg(1.5));
        assertEquals("0,125", Producto.formatoKg(0.125));
        assertEquals("18,5", Producto.formatoKg(18.5));
    }

    @Test
    public void formatoPrecioUsaMilesChilenos() {
        assertEquals("$0", Producto.formatoPrecio(0));
        assertEquals("$5.200", Producto.formatoPrecio(5_200));
        assertEquals("$14.500", Producto.formatoPrecio(14_500));
        assertEquals("$1.000.000", Producto.formatoPrecio(1_000_000));
    }
}
