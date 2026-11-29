---
status: accepted
date: 2026-11-29
deciders: Sokir1
consulted: []
informed: []
---

# 4. Usar bajas lógicas para conservar el historial

## Contexto y problema

Un producto puede dejar de venderse, pero sus movimientos pasados deben seguir
existiendo para auditoría y reportes. `MOVIMIENTO` referencia `PRODUCTO` con
clave foránea; un borrado físico con `CASCADE` eliminaría el historial, y un
borrado sin cascada fallaría por la FK o dejaría movimientos huérfanos. Además,
las consultas de catálogo no deben mostrar productos retirados.

La app también necesita desactivar usuarios para revocar el acceso sin perder
su rastro en los movimientos.

## Factores de decisión

- Preservar `MOVIMIENTO` y la integridad referencial.
- Mantener el catálogo y las búsquedas limpias para el usuario.
- Evitar migraciones destructivas y permitir auditoría.
- No introducir una tabla de archivo ni duplicar datos.
- Mantener el modelo simple para un dispositivo único.

## Opciones consideradas

1. **Bandera `activo` (baja lógica)** en productos, categorías y usuarios
   (elegida).
2. Borrado físico con `ON DELETE CASCADE`.
3. Borrado físico con `ON DELETE SET NULL` y campos históricos denormalizados.
4. Tabla de archivo (`PRODUCTO_ARCHIVADO`) o un estado enumerado separado.

## Resultado de la decisión

Se usa una **bandera `activo`**:

- `PRODUCTO.activo` (0/1): `eliminarProducto` hace `UPDATE activo=0`; las
  consultas de catálogo (`listarProductos`, `actualizarProducto`) filtran
  `activo=1`; el historial hace `JOIN` sin filtrar y sigue mostrando el
  producto.
- `CATEGORIA.activo`: se siembra en 1 y solo las activas se ofrecen al crear o
  editar productos. La UI actual no expone la desactivación.
- `USUARIO.activo`: `autenticar` y `usuarioActivo` exigen 1; el administrador
  puede desactivar cuentas, pero no la propia ni cambiar su propio rol.
- `PROVEEDOR` y `ROL` no tienen borrado ni bandera: la UI de proveedores
  permite alta y listado (la edición existe en `DBHelper` pero no está
  expuesta); los roles se pueden crear y editar. El nombre `ADMIN` está
  protegido porque el sistema lo usa para permisos.

No se usa `ON DELETE CASCADE` ni `SET NULL`. No hay borrado físico de productos
desde la app.

### Consecuencias

- **Positivas:** el historial y las claves foráneas se conservan; la baja es
  reversible por SQL; el catálogo se mantiene limpio; no hace falta duplicar
  productos en otra tabla; la auditoría básica queda intacta.
- **Negativas:** todas las consultas nuevas deben recordar filtrar `activo=1`;
  el `UNIQUE` del SKU sigue ocupado por productos inactivos, así que el SKU no
  se puede reutilizar sin editar la fila; no hay pantalla de reactivación; los
  datos inactivos crecen con el tiempo; `obtenerProducto` no filtra y puede
  devolver un producto inactivo si se llama con su id.
- **Neutras:** `CATEGORIA.activo` no tiene UI de desactivación y `PROVEEDOR`/
  `ROL` no participan del patrón; la semántica de "activo" no es uniforme entre
  entidades.

## Pros y contras de las opciones

### Bandera `activo` (elegida)

- **Pros:** mínima complejidad, historial intacto, FK satisfechas, sin tablas
  extra.
- **Contras:** filtros repetidos, SKU bloqueado, sin reactivación, posible
  acumulación de filas inactivas.

### Borrado físico con `CASCADE`

- **Pros:** modelo limpio y sin filas inactivas.
- **Contras:** destruye el historial de movimientos; inaceptable para auditoría
  y para el requisito de conservar el historial.

### Borrado con `SET NULL` + campos históricos

- **Pros:** mantiene movimientos sin FK al producto.
- **Contras:** obliga a denormalizar SKU/nombre en cada movimiento y a decidir
  qué hacer con reportes; más complejo que una bandera.

### Tabla de archivo o estado enumerado

- **Pros:** separa claramente activos de archivados.
- **Contras:** duplica estructura y consultas; el estado enumerado no aporta
  sobre `activo` 0/1 en este alcance; más migraciones.

## Más información

- `DBHelper.eliminarProducto`, `listarProductos`, `actualizarProducto`,
  `autenticar`, `usuarioActivo`.
- `ProductoActivity.confirmarEliminar` (solo ADMIN).
- `UsuariosActivity` (activación de usuarios).
- `docs/ARCHITECTURE.md`, sección 5.
