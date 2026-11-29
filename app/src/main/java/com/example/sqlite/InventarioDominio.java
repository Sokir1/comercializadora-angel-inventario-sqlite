package com.example.sqlite;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Locale;

/**
 * Reglas de dominio puras del inventario, sin dependencias de Android.
 *
 * <p>La base SQLite guarda el stock como {@code INTEGER} en gramos y aplica las
 * mismas invariantes con restricciones {@code CHECK} (esquema v6). Esta clase
 * concentra la parte verificable en la JVM: conversión y formato de unidades,
 * validación de movimientos, stock no negativo y clave de comparación del SKU.
 * Las Activities y {@link DBHelper} la usan para no duplicar esas reglas, y las
 * pruebas de {@code app/src/test} la ejecutan sin emulador.</p>
 */
public final class InventarioDominio {

    /** Un kilogramo equivale a 1000 gramos enteros. */
    public static final long GRAMOS_POR_KILO = 1_000L;

    /** Límite operativo: hasta mil millones de kilogramos (1e12 gramos). */
    public static final long KILOS_MAXIMOS = 1_000_000_000L;

    /** Tope de stock admitido, igual al límite de {@code DBHelper.registrarMovimiento}. */
    public static final long STOCK_MAXIMO_GRAMOS = KILOS_MAXIMOS * GRAMOS_POR_KILO;

    /** Los únicos tipos que un operador puede registrar. */
    public static final String TIPO_ENTRADA = "ENTRADA";
    public static final String TIPO_SALIDA = "SALIDA";

    private InventarioDominio() {
        // Clase de utilidades: no se instancia.
    }

    // ------------------------------------------------------------------ Unidades

    /**
     * Convierte kilogramos (máximo tres decimales) a gramos enteros.
     *
     * @throws IllegalArgumentException si el valor no es finito, es negativo,
     *         excede el límite o tiene más precisión que un gramo
     */
    public static long gramos(double kg) {
        if (!Double.isFinite(kg) || kg < 0 || kg > KILOS_MAXIMOS
                || Math.abs(kg * GRAMOS_POR_KILO - Math.rint(kg * GRAMOS_POR_KILO)) > 0.0001) {
            throw new IllegalArgumentException("Use kilos positivos con hasta tres decimales (gramos).");
        }
        return Math.round(kg * GRAMOS_POR_KILO);
    }

    /**
     * Convierte gramos enteros a kilogramos para la interfaz.
     *
     * @throws IllegalArgumentException si el stock es negativo
     */
    public static double kilos(long gramos) {
        if (gramos < 0) {
            throw new IllegalArgumentException("El stock no puede ser negativo.");
        }
        return gramos / (double) GRAMOS_POR_KILO;
    }

    /**
     * Formatea kilogramos con coma decimal y sin ceros sobrantes, tal como los
     * muestra la aplicación (por ejemplo {@code 1,5}).
     */
    public static String formatoKg(double kg) {
        if (kg == Math.rint(kg)) {
            return String.valueOf((long) kg);
        }
        return BigDecimal.valueOf(kg).stripTrailingZeros().toPlainString().replace('.', ',');
    }

    /**
     * Formatea gramos enteros como kilogramos sin pasar por {@code double}:
     * {@code 1500 -> "1,5"}, {@code 1005 -> "1,005"} y {@code 1000 -> "1"}.
     * Admite valores negativos para mostrar deltas, aunque el stock persistido
     * nunca lo sea.
     */
    public static String formatoGramos(long gramos) {
        return BigDecimal.valueOf(gramos, 3).stripTrailingZeros().toPlainString().replace('.', ',');
    }

    // -------------------------------------------------------------- Stock

    /** Indica si un stock en gramos es válido: entero no negativo dentro del tope. */
    public static boolean stockValido(long gramos) {
        return gramos >= 0 && gramos <= STOCK_MAXIMO_GRAMOS;
    }

    /**
     * Aplica un delta de gramos a un stock existente y devuelve el resultado,
     * sin permitir stock negativo, valores fuera de rango ni desbordamiento.
     *
     * <p>La actualización real en SQLite sigue usando
     * {@code stock_actual = stock_actual + ?} con la misma cota en el {@code WHERE},
     * de modo que la base conserva la garantía aunque haya escrituras concurrentes.</p>
     *
     * @throws IllegalArgumentException si el stock actual no es válido, el delta
     *         es cero o el resultado queda fuera de rango
     */
    public static long aplicarDelta(long stockActualGramos, long deltaGramos) {
        if (!stockValido(stockActualGramos)) {
            throw new IllegalArgumentException("El stock actual no es válido.");
        }
        if (deltaGramos == 0) {
            throw new IllegalArgumentException("La cantidad debe ser distinta de cero.");
        }
        long resultado;
        try {
            resultado = Math.addExact(stockActualGramos, deltaGramos);
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException("El stock resultante está fuera de rango.", e);
        }
        if (!stockValido(resultado)) {
            throw new IllegalArgumentException("El stock resultante está fuera de rango.");
        }
        return resultado;
    }

    /**
     * Regla de aviso de reposición: hay stock bajo cuando el stock es menor o
     * igual al mínimo, igual que {@code Producto.stockBajo()} y la consulta
     * {@code contarStockBajo()}.
     *
     * @throws IllegalArgumentException si alguno de los valores no es un stock válido
     */
    public static boolean stockBajo(long stockGramos, long minimoGramos) {
        if (!stockValido(stockGramos) || !stockValido(minimoGramos)) {
            throw new IllegalArgumentException("Los valores de stock deben ser enteros no negativos.");
        }
        return stockGramos <= minimoGramos;
    }

    // -------------------------------------------------------------- Movimientos

    /**
     * Valida un movimiento de inventario antes de escribir en SQLite.
     *
     * @param tipo        {@code ENTRADA} o {@code SALIDA}
     * @param cantidadGramos cantidad entera positiva
     * @param motivo      texto no vacío
     * @param proveedorId proveedor opcional; solo se admite en entradas
     * @throws IllegalArgumentException con el mensaje que muestra la aplicación
     */
    public static void validarMovimiento(String tipo, long cantidadGramos, String motivo, Long proveedorId) {
        if (cantidadGramos <= 0 || !esTipoRegistrable(tipo)
                || motivo == null || motivo.trim().isEmpty()) {
            throw new IllegalArgumentException("Indique tipo, cantidad mayor a cero y motivo.");
        }
        if (proveedorId != null && !TIPO_ENTRADA.equals(tipo)) {
            throw new IllegalArgumentException("Proveedor solo en entradas.");
        }
    }

    /** Indica si el tipo de movimiento puede registrarse desde la aplicación. */
    public static boolean esTipoRegistrable(String tipo) {
        return TIPO_ENTRADA.equals(tipo) || TIPO_SALIDA.equals(tipo);
    }

    /**
     * Devuelve el delta con signo que corresponde a un tipo de movimiento.
     * Los movimientos históricos {@code INICIAL} del esquema no se registran
     * desde la interfaz y por eso se rechazan aquí.
     *
     * @throws IllegalArgumentException si la cantidad no es positiva o el tipo no
     *         es registrable
     */
    public static long deltaGramos(String tipo, long cantidadGramos) {
        if (cantidadGramos <= 0) {
            throw new IllegalArgumentException("La cantidad debe ser mayor que cero.");
        }
        if (TIPO_ENTRADA.equals(tipo)) {
            return cantidadGramos;
        }
        if (TIPO_SALIDA.equals(tipo)) {
            return -cantidadGramos;
        }
        throw new IllegalArgumentException("Tipo de movimiento inválido: use ENTRADA o SALIDA.");
    }

    // -------------------------------------------------------------- SKU

    /**
     * Clave de comparación del SKU: sin espacios exteriores y en mayúsculas.
     * Coincide con la unicidad {@code COLLATE NOCASE} de la columna
     * {@code sku_codigo}, que hace que {@code abc} y {@code ABC} sean el mismo SKU.
     * Devuelve cadena vacía para {@code null}.
     */
    public static String claveSku(String sku) {
        return sku == null ? "" : sku.trim().toUpperCase(Locale.ROOT);
    }

    /** Indica si un SKU es utilizable: su clave no está vacía. */
    public static boolean skuValido(String sku) {
        return !claveSku(sku).isEmpty();
    }

    /**
     * Comprueba si el SKU candidato ya existe en una colección, sin distinguir
     * mayúsculas ni espacios exteriores. {@code skuActual} permite excluir el
     * propio registro durante una edición.
     *
     * @param candidato  SKU que se quiere guardar
     * @param existentes SKUs ya registrados
     * @param skuActual  SKU del producto que se edita, o {@code null} al crear
     */
    public static boolean skuRepetido(String candidato, Collection<String> existentes, String skuActual) {
        String claveCandidato = claveSku(candidato);
        String claveActual = claveSku(skuActual);
        if (claveCandidato.isEmpty()) {
            return false;
        }
        for (String existente : existentes) {
            String claveExistente = claveSku(existente);
            if (claveExistente.isEmpty() || claveExistente.equals(claveActual)) {
                continue;
            }
            if (claveExistente.equals(claveCandidato)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Valida la identidad mínima que exige la tabla {@code PRODUCTO}
     * ({@code sku_codigo} y {@code nombre} con texto no vacío).
     *
     * @throws IllegalArgumentException si falta el SKU o el nombre
     */
    public static void validarIdentidad(String sku, String nombre) {
        if (sku == null || sku.trim().isEmpty() || nombre == null || nombre.trim().isEmpty()) {
            throw new IllegalArgumentException("SKU y nombre son obligatorios.");
        }
    }
}
