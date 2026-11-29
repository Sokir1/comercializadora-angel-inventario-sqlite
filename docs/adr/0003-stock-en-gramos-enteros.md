---
status: accepted
date: 2026-11-29
deciders: Sokir1
consulted: []
informed: []
---

# 3. Persistir el stock en gramos enteros

## Contexto y problema

El inventario se vende por kilogramo y la bodega trabaja con tres decimales
(gramos): 0,125 kg, 2,125 kg, etc. SQLite no tiene un tipo decimal exacto; usar
`REAL` en kilogramos acumula errores de coma flotante al sumar y restar
movimientos, y comparar `stock_actual <= stock_minimo` puede fallar en los
bordes.

La base heredada (v5) guardaba `stock` y `stock_minimo` como `REAL` en kg. La
versión 6 normalizó el esquema y migró esos valores.

## Factores de decisión

- Exactitud en sumas/restas de stock y comparaciones de umbral.
- Representar tres decimales de kilogramo sin pérdida.
- Compatibilidad con SQLite y `ContentValues`/`Cursor` nativos.
- Validación clara de entradas de usuario (kg con hasta tres decimales).
- Migración segura de datos existentes sin cambiar identificadores.

## Opciones consideradas

1. **Enteros en gramos** (elegida).
2. `REAL` en kilogramos (esquema heredado).
3. `BigDecimal` serializado como texto.
4. Enteros en miligramos u otra unidad menor.

## Resultado de la decisión

Se persiste **gramos enteros**:

- `PRODUCTO.stock_actual` y `PRODUCTO.stock_minimo` en gramos;
- `MOVIMIENTO.cantidad` en gramos;
- `precio_kg` sigue siendo un entero en CLP **por kilogramo**.

La UI mantiene kilogramos con hasta tres decimales. `DBHelper.gramos(double)`
valida finitud, no negatividad, rango máximo y que el valor sea múltiplo de
0,001 kg (tolerancia `0.0001`) antes de `Math.round`. Al leer, `SELECT_PRODUCTO`
divide por `1000.0`; al mostrar, `Producto.formatoKg` usa coma decimal y elimina
ceros sobrantes. `Producto.formatoPrecio` formatea CLP con locale `es-CL`.

Límites actuales:

- `gramos()` rechaza `kg > 1.000.000.000` (10⁹ kg = 10¹² g) y valores no
  finitos.
- El `UPDATE` de movimientos exige que el stock resultante quede entre 0 y
  `1000000000000` gramos.
- Los `CHECK` de tabla exigen enteros y `>= 0`; el tope superior se aplica en la
  operación, no en el `CHECK` de columna.

La migración v6 convierte con
`CAST(round(p.stock * 1000) AS INTEGER)` y
`CAST(round(p.stock_minimo * 1000) AS INTEGER)`, conserva `id_producto` y genera
SKU `LEG-%06d` para los productos heredados.

### Consecuencias

- **Positivas:** sumas y comparaciones exactas; no se acumulan errores de coma
  flotante; el tipo entero es portable y eficiente; la migración conserva los
  tres decimales heredados.
- **Negativas:** toda la UI y los reportes deben convertir unidades; es fácil
  mezclar gramos y kilogramos al agregar código; `precio_kg` no se puede
  multiplicar directamente por `stock_actual` sin dividir por 1000; los valores
  máximos están acotados y hay que validarlos; el stock inicial de un producto
  nuevo se escribe directo, sin movimiento `INICIAL`.
- **Neutras:** SQLite almacena el entero como `INTEGER`; el `CHECK` de tipo es
  la garantía de que no se cuele un `REAL` por una ruta alternativa.

## Pros y contras de las opciones

### Enteros en gramos (elegida)

- **Pros:** exactitud, simplicidad, buen rendimiento, migración directa desde
  kg con redondeo.
- **Contras:** conversiones en cada borde de UI/datos y riesgo de mezclar
  unidades.

### `REAL` en kilogramos

- **Pros:** coincide con la unidad de la UI y con el esquema heredado.
- **Contras:** errores de coma flotante al acumular movimientos; comparaciones
  de umbral imprecisas; ya fue la causa de la normalización v6.

### `BigDecimal` como texto

- **Pros:** precisión decimal arbitraria.
- **Contras:** SQLite no lo soporta de forma nativa; ordenar y sumar requiere
  conversión; `ContentValues`/`Cursor` no lo manejan; complejidad innecesaria
  para tres decimales.

### Miligramos

- **Pros:** aún más precisión.
- **Contras:** la UI solo usa gramos; los valores crecen y el rango útil se
  reduce; no aporta al negocio.

## Más información

- `DBHelper.gramos`, `SELECT_PRODUCTO`, `registrarMovimiento` y
  `migrarInventario`.
- `Producto.formatoKg` y `Producto.stockBajo`.
- `docs/ARCHITECTURE.md`, sección 4.1.
