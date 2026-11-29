---
status: accepted
date: 2026-11-29
deciders: Sokir1
consulted: []
informed: []
---

# 2. Usar SQLiteOpenHelper con SQL explícito y migraciones manuales

## Contexto y problema

El inventario necesita relaciones (producto-categoría, movimiento-producto,
usuario-rol, movimiento-proveedor), restricciones de integridad y un historial
que no se pierda al cambiar el esquema. La app ya tiene seis versiones de
esquema y un paso delicado v5→v6 que convierte stock de `REAL` en kg a enteros
en gramos conservando identificadores.

Hay que decidir cómo acceder a SQLite: `SQLiteOpenHelper` con SQL manual, Room
con entidades/DAOs generados, u otra capa.

## Factores de decisión

- Control explícito de `CHECK`, `UNIQUE`, `COLLATE NOCASE`, claves foráneas e
  índices.
- Migraciones verificables y atómicas (con rollback ante error), sin pérdida de datos.
- Pocas dependencias y ausencia de procesamiento de anotaciones (KSP/kapt).
- Transparencia del SQL para revisión y portafolio.
- Compatibilidad con Java y con pruebas instrumentadas existentes.

## Opciones consideradas

1. **`SQLiteOpenHelper` con DDL y DML explícitos, migraciones manuales**
   (elegida).
2. Room con entidades, DAOs y `Migration`.
3. `SQLiteDatabase` abierto directamente sin helper.
4. Un ORM externo (Realm u otro).

## Resultado de la decisión

Se usa un único `DBHelper extends SQLiteOpenHelper` que:

- define el DDL en `onCreate` y los pasos incrementales en `onUpgrade`;
- mantiene `DB_VERSION = 6`;
- expone métodos de negocio (`autenticar`, `listarProductos`,
  `registrarMovimiento`, etc.) que usan `rawQuery`, `execSQL` y `ContentValues`
  con parámetros `?`;
- centraliza las transacciones de escritura;
- activa claves foráneas en `onConfigure`.

Las migraciones son **solo ascendentes**. Cada cambio de esquema debe:

1. incrementar `DB_VERSION`;
2. agregar el paso en `onUpgrade` sin borrar datos;
3. actualizar `docs/esquema.sql`;
4. agregar una prueba instrumentada de migración;
5. documentar el cambio en el ADR o en `CHANGELOG.md` cuando corresponda.

`docs/esquema.sql` es una referencia, no la fuente de verdad: el DDL real vive
en `DBHelper`.

### Consecuencias

- **Positivas:** control total de SQL y de las restricciones; migraciones
  explícitas y auditables; sin KSP/kapt ni dependencias de Room; el código
  demuestra manejo directo de cursores, transacciones y `PRAGMA`.
- **Negativas:** no hay verificación de SQL en tiempo de compilación; el DDL y
  `docs/esquema.sql` pueden desincronizarse; `DBHelper` concentra demasiadas responsabilidades; las migraciones requieren pruebas manuales
  instrumentadas; errores de nombres de columna solo aparecen en ejecución.
- **Neutras:** Room habría generado parte del código y facilitado `Flow`, pero
  habría ocultado el SQL que el proyecto quiere mostrar y agregado
  procesamiento de anotaciones.

## Pros y contras de las opciones

### SQLiteOpenHelper + SQL explícito (elegida)

- **Pros:** control fino, transparencia, cero generación de código, fácil de
  inspeccionar en una revisión.
- **Contras:** mantenimiento manual, riesgo de deriva del esquema, helper
  monolítico.

### Room

- **Pros:** verificación de consultas, migraciones asistidas, integración con
  LiveData/Flow, menos boilerplate.
- **Contras:** nueva dependencia y procesador de anotaciones; el SQL queda
  detrás de DAOs; las migraciones siguen necesitando pruebas; el objetivo del
  proyecto es demostrar SQLite nativo.

### SQLiteDatabase directo

- **Pros:** aún menos abstracción.
- **Contras:** habría que reimplementar el control de versión, apertura y
  migraciones que `SQLiteOpenHelper` ya ofrece; más código propenso a errores.

### ORM externo

- **Pros:** productividad en modelos complejos.
- **Contras:** dependencia pesada, menor control de restricciones SQLite y
  riesgo de comportamientos ocultos; innecesario para cinco entidades.

## Más información

- `app/src/main/java/com/example/sqlite/DBHelper.java`.
- `docs/esquema.sql` (referencia v6).
- `app/src/androidTest/java/com/example/sqlite/InventarioDatabaseTest.java`.
- `docs/ARCHITECTURE.md`, sección 6.
