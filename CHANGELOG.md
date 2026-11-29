# Changelog

Todos los cambios relevantes de este proyecto se documentan en este archivo.

El formato sigue [Keep a Changelog](https://keepachangelog.com/es-ES/1.1.0/) y
el versionado se inspira en [Semantic Versioning](https://semver.org/lang/es/).
La aplicación actual declara `versionName = "1.0"` en Gradle; el salto a
`3.0.0` se aplicará al publicar la release planificada.

## [Unreleased] — 3.0.0

Versión de mejora de calidad, automatización y documentación sobre la base
funcional 1.0.0. No cambia el comportamiento de la app ni el esquema SQLite.

### Added

- Workflow de integración continua `.github/workflows/ci.yml` para push y pull
  request a `master`/`main`: JDK 25, Android SDK Platform 37, Build Tools
  36.0.0, caché de Gradle, `test`, `lint` y `assembleDebug`.
- Workflow `.github/workflows/codeql.yml` con análisis CodeQL de Java en push,
  pull request y programación semanal.
- `LICENSE` con licencia MIT para Sokir1.
- `SECURITY.md` con canal de reporte privado, versiones soportadas y postura de
  seguridad del almacenamiento local SQLite.
- `CONTRIBUTING.md` con requisitos, comandos de verificación, convenciones y
  checklist de pull request.
- `docs/ARCHITECTURE.md` con contexto, capas, diagrama de flujo, `erDiagram` del
  esquema v6, invariante de gramos enteros, transacciones, bajas lógicas,
  migraciones, seguridad local y deuda técnica.
- Cinco ADR en formato MADR en `docs/adr/`: Java/Android nativo,
  `SQLiteOpenHelper` con SQL explícito y migraciones, stock en gramos enteros,
  bajas lógicas y Material Components en XML.
- Este `CHANGELOG.md`.

### Changed

- La documentación de arquitectura y las decisiones quedan versionadas junto al
  código, con enlaces entre ADR y esquema real.

### Security

- CodeQL analiza el código Java de forma recurrente para detectar patrones de
  seguridad y calidad.
- CI compila sin secretos y no requiere credenciales, keystores ni servicios
  externos.

### Planned

- Migrar el hash de contraseñas a una función con sal y costo configurable
  (PBKDF2/Argon2/bcrypt) y eliminar la cuenta demo del flujo de producción.
- Separar `DBHelper` en repositorios/DAOs y mover el acceso a SQLite fuera del
  hilo principal.
- Incorporar pruebas instrumentadas a un pipeline con emulador o Robolectric.
- Evaluar respaldo/exportación cifrada antes de agregar sincronización.
- Reemplazar el `applicationId` de ejemplo y preparar la firma de release.

## [1.0.0] - 2026-10-16

Primera base funcional del inventario de bodega. Aplicación Android nativa en
Java con almacenamiento local SQLite, sin backend ni sincronización.

### Added

- Inicio de sesión con usuarios activos, roles `ADMIN`/`BODEGUERO` y sesión
  local persistida en `SharedPreferences`.
- Panel principal con resumen de productos activos, conteo de stock bajo y
  accesos según el rol.
- Inventario con búsqueda por nombre/SKU, indicador de stock bajo y edición de
  productos.
- Alta, edición y baja lógica de productos con SKU único sin distinguir
  mayúsculas, descripción, categoría, precio por kg y stock mínimo.
- Registro de movimientos de entrada y salida con motivo, usuario responsable y
  proveedor opcional en entradas.
- Actualización atómica de stock y alta del movimiento dentro de una misma
  transacción; rechazo de cantidades inválidas, stock insuficiente, producto
  inactivo o proveedor inválido.
- Historial de movimientos con fecha, SKU, producto, tipo, cantidad, usuario,
  motivo y proveedor.
- Administración de categorías, proveedores, usuarios y roles; el rol `ADMIN`
  no se puede renombrar desde la UI y un administrador no puede desactivarse a
  sí mismo.
- Esquema SQLite v6 con claves foráneas, restricciones `CHECK`/`UNIQUE`, índices
  `idx_producto_categoria` e `idx_movimiento_producto` y migración desde v5 con
  conservación de identificadores, stock y proveedores.
- Stock persistido en gramos enteros y mostrado/ingresado en kilogramos con
  hasta tres decimales; precios enteros en CLP por kilogramo.
- Bajas lógicas de productos para conservar el historial de movimientos.
- Interfaz Material 3 con tema día/noche, layouts XML y componentes Material
  (botones, campos de texto, diálogos, switch, toggle group y autocompletado).
- Referencia del esquema en `docs/esquema.sql` y pruebas instrumentadas de
  creación, validación, movimientos, bajas lógicas, categorías y migraciones.

### Security

- Base SQLite privada de la app, sin cifrado propio, sin permiso `INTERNET` y
  con `android:allowBackup="false"`.
- Contraseñas almacenadas como hash SHA-256; la cuenta de demostración
  `admin`/`admin123` se siembra al crear la base y debe cambiarse antes de usar
  datos reales.

### Known limitations

- El hash de contraseñas no usa sal ni derivación lenta.
- El acceso a SQLite se ejecuta en el hilo principal.
- `DBHelper` concentra esquema, migraciones y acceso a datos; no hay capa de
  repositorio.
- Las pruebas instrumentadas requieren emulador/dispositivo y no se ejecutan en
  CI.
- La autorización por rol se aplica en la UI, no en la capa de datos.
- No hay respaldo, exportación ni sincronización.
