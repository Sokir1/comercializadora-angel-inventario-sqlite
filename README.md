# Comercializadora Ángel · Inventario Android

[English](README.en.md) · **Español**

![Java 11](https://img.shields.io/badge/Java-11-ED8B00?logo=openjdk&logoColor=white)
![Android SDK 37](https://img.shields.io/badge/Android_SDK-37-3DDC84?logo=android&logoColor=white)
![SQLite](https://img.shields.io/badge/SQLite-3-003B57?logo=sqlite&logoColor=white)
![Material Components](https://img.shields.io/badge/Material_Components-1.14.0-757575?logo=materialdesign&logoColor=white)
[![CI](https://github.com/Sokir1/comercializadora-angel-inventario-sqlite/actions/workflows/ci.yml/badge.svg)](https://github.com/Sokir1/comercializadora-angel-inventario-sqlite/actions/workflows/ci.yml)
[![CodeQL](https://github.com/Sokir1/comercializadora-angel-inventario-sqlite/actions/workflows/codeql.yml/badge.svg)](https://github.com/Sokir1/comercializadora-angel-inventario-sqlite/actions/workflows/codeql.yml)
![Licencia MIT](https://img.shields.io/badge/licencia-MIT-3c873a)

Aplicación Android **offline** para la bodega de **Comercializadora Ángel** (Ovalle, Chile): inventario de frutos secos, semillas, frutas deshidratadas y mezclas, con productos, categorías, proveedores, usuarios y movimientos de entrada y salida. Todo vive en una base **SQLite** local, sin backend ni sincronización. El stock se persiste en **gramos enteros** para que la interfaz pueda trabajar en kilogramos con tres decimales sin arrastrar errores de coma flotante.

## El dominio en 6 reglas

1. **Precisión de un gramo.** `stock_actual`, `stock_minimo` y `cantidad` son `INTEGER` en gramos. La interfaz captura kilogramos y `InventarioDominio.gramos` exige hasta tres decimales, valores finitos y un tope de mil millones de kg antes de convertir (`1,005 kg → 1005 g`). La migración v6 convierte los saldos heredados con `CAST(round(stock * 1000) AS INTEGER)`.
2. **SKU único sin distinguir mayúsculas.** La columna `sku_codigo` es `TEXT NOT NULL COLLATE NOCASE UNIQUE CHECK(length(trim(sku_codigo)) > 0)`: `abc` y `ABC` son el mismo SKU. `InventarioDominio.claveSku` reproduce esa comparación —sin espacios exteriores y en mayúsculas— y permite detectar duplicados en la capa pura.
3. **Stock y movimiento en una sola transacción.** `DBHelper.registrarMovimiento` actualiza el saldo y luego inserta la fila de `MOVIMIENTO`. Si falla una validación, una referencia o el rango de stock, la transacción completa se revierte y no queda historial huérfano.
4. **El stock nunca es negativo.** La actualización usa `stock_actual = stock_actual + ?` con `BETWEEN 0 AND 1000000000000` y `activo = 1` en el `WHERE`; una salida mayor al saldo no modifica nada. La misma invariante está en el `CHECK (typeof(stock_actual) = 'integer' AND stock_actual >= 0)` y en `InventarioDominio.aplicarDelta`, que además evita el desbordamiento de `long`.
5. **Bajas lógicas.** Deshabilitar un producto pone `activo = 0`; no se borra la fila. El catálogo solo lista `activo = 1`, la edición exige un producto activo y el historial de movimientos se conserva completo.
6. **Catálogo consistente.** Un producto referencia una categoría por `id_categoria` y solo se puede asignar una categoría activa; renombrar una categoría no rompe los productos. El proveedor es opcional y **solo se admite en entradas** (`CHECK (tipo = 'ENTRADA' OR id_proveedor IS NULL)`); los movimientos registrables son `ENTRADA` y `SALIDA`, con cantidad positiva y motivo obligatorio.

Las restricciones viven en el esquema v6 ([`docs/esquema.sql`](docs/esquema.sql)) y en [`DBHelper`](app/src/main/java/com/example/sqlite/DBHelper.java); la parte pura y verificable en JVM está extraída en [`InventarioDominio`](app/src/main/java/com/example/sqlite/InventarioDominio.java).

## Qué permite hacer

- **Iniciar sesión** con usuarios activos, guardar la sesión en `SharedPreferences` y revalidar en cada pantalla que el usuario siga habilitado.
- **Administrar el catálogo**: crear y editar productos con SKU, nombre, descripción, categoría, precio por kilo, stock mínimo y stock inicial; buscar por nombre o SKU.
- **Consultar inventario** con el total de productos, el conteo de stock bajo y una lista que resalta la reposición pendiente.
- **Registrar movimientos** de entrada y salida con motivo, responsable y proveedor opcional en las entradas; consultar el historial con fecha, SKU, cantidad y usuario.
- **Gestionar categorías, proveedores, usuarios y roles** desde sus pantallas: altas y ediciones de categorías, usuarios y roles; registro y detalle de proveedores; y validación de unicidad.
- **Trabajar sin conexión**: la base se crea en el almacenamiento privado de la app en el primer arranque, con datos de demostración.

La cuenta inicial de la demo es **`admin` / `admin123`**. Es una credencial fija de ejemplo definida en el código; no debe usarse con información real (ver [Seguridad](#seguridad-y-limitaciones)).

## Arquitectura

```mermaid
flowchart LR
    subgraph UI["Presentación · Activities"]
        Login[LoginActivity]
        Base[ProtegidaActivity<br/>sesión + usuario activo]
        Pantallas[Menú · Inventario · Producto<br/>Movimientos · Categorías<br/>Proveedores · Usuarios]
    end

    Ses[SessionManager<br/>SharedPreferences]
    Dom[InventarioDominio<br/>reglas puras]
    Db[DBHelper<br/>SQLiteOpenHelper]
    Sql[(SQLite v6<br/>stock en gramos)]

    Login --> Db
    Base --> Ses
    Base --> Db
    Pantallas --> Db
    Pantallas --> Dom
    Db --> Dom
    Db --> Sql
```

No hay capa de repositorios: cada Activity abre un `DBHelper` de corta vida y lo cierra al terminar. `ProtegidaActivity` centraliza la guarda de sesión: si no hay sesión o el usuario fue desactivado, cierra la sesión y vuelve al login. `DBHelper` concentra el esquema, las migraciones v2–v6, las consultas y la escritura transaccional de movimientos; `InventarioDominio` no importa nada de Android y por eso sus reglas se prueban en la JVM.

## Estructura

| Ruta | Contenido |
| --- | --- |
| `app/src/main/java/com/example/sqlite/` | 9 Activities (una base), 5 modelos, `DBHelper`, `SessionManager` e `InventarioDominio` |
| `app/src/main/res/layout/` | 12 layouts XML de pantallas y diálogos |
| `app/src/main/res/values/` | Tema Material, colores y textos |
| `app/src/test/java/` | 5 clases de pruebas JVM puras (JUnit 4) |
| `app/src/androidTest/java/` | Pruebas instrumentadas de SQLite y paquete |
| `docs/esquema.sql` | Esquema v6 de referencia, sin datos |
| `gradle/libs.versions.toml` | Catálogo de versiones (AGP, JUnit, AndroidX, Material) |
| `.github/workflows/` | CI y CodeQL de GitHub Actions |

## Compilar, ejecutar y probar

Requisitos: **Android Studio** compatible con **Android Gradle Plugin 9.3.3**, **Android SDK 37** y un **JDK 25** para el daemon de Gradle (el wrapper incluido es **Gradle 9.5.0**; `gradle/gradle-daemon-jvm.properties` fija esa toolchain). El código Java compila con *source/target* 11 y la app corre desde **Android 11 (API 30)**.

```bash
# Linux / macOS
chmod +x gradlew                     # idempotente: el wrapper se versiona ejecutable (100755)
export GRADLE_OPTS="-Xmx512m"        # opcional: builds en equipos con poca memoria
./gradlew test                        # pruebas JVM, sin emulador
./gradlew connectedAndroidTest        # pruebas instrumentadas, requiere emulador o dispositivo
./gradlew assembleDebug               # APK de depuración
```

```powershell
# Windows
.\gradlew.bat test
.\gradlew.bat connectedAndroidTest
.\gradlew.bat assembleDebug
```

El APK queda en `app/build/outputs/apk/debug/app-debug.apk`. `connectedAndroidTest` ejecuta la misma suite conectada para todas las variantes; `connectedDebugAndroidTest` es la tarea equivalente solo para `debug`. La configuración declarada es `compileSdk`/`targetSdk` 37 y `minSdk` 30.

La CI de GitHub Actions ejecuta `./gradlew test`, `lint` y `assembleDebug` en cada push y pull request con JDK 25 y Android SDK 37; CodeQL analiza el código Java. Las pruebas instrumentadas no corren en CI porque necesitan un emulador o un dispositivo.

Para abrirlo en el emulador: crea un dispositivo API 30 o superior, selecciona el módulo `app` y ejecuta. La base SQLite (`BD_EJEMPLO.db`, versión 6) se crea sola; no hay que importar `docs/esquema.sql`.

### Pruebas JVM (sin emulador)

`app/src/test` cubre la lógica que no depende de Android. Las clases puras se compilan y ejecutan en cualquier JVM; `DBHelper` delega en ellas para que no existan dos versiones de la regla.

| Clase | Qué verifica | Casos |
| --- | --- | --- |
| `UnidadesInventarioTest` | Conversión kg ↔ gramos, límites, formatos con coma | 12 |
| `StockInvariantesTest` | Tope de stock, deltas, stock negativo, aviso de reposición | 10 |
| `MovimientoSkuTest` | Tipos, cantidad, motivo, proveedor, SKU normalizado y único | 16 |
| `ProductoTest` | Aviso de stock bajo y formatos de kilo y precio | 7 |
| `ProveedorTest` | Normalización de RUT y validación de teléfono | 6 |
| **Total** | | **51** |

### Pruebas instrumentadas (requieren Android)

[`InventarioDatabaseTest`](app/src/androidTest/java/com/example/sqlite/InventarioDatabaseTest.java) crea bases temporales con nombres propios y las elimina al terminar. Verifica creación, búsqueda y edición; unicidad de SKU; cantidades y categorías; movimientos atómicos y stock insuficiente; baja lógica con historial; renombrado de categorías; migración v5 conservando identificadores y stock; y rechazo de un esquema de proveedor desconocido sin perder datos. `ExampleInstrumentedTest` comprueba el paquete de la aplicación.

```bash
./gradlew connectedDebugAndroidTest
```

### Estado de verificación de esta revisión

**Estado al 2026-11-29**, en un VPS Linux con OpenJDK 21.0.12 y sin Android SDK:

- **Capa pura:** `javac --release 11` compiló `InventarioDominio`, `Producto`, `Proveedor` y las cinco clases de prueba; `org.junit.runner.JUnitCore` ejecutó **51 pruebas, 0 fallos** con JUnit 4.13.2.
- **Gradle:** `export GRADLE_OPTS="-Xmx512m" && ./gradlew test` descargó Gradle 9.5.0, calculó el grafo de tareas y falló en **2m 5s** con `SDK location not found. Define a valid SDK location with an ANDROID_HOME environment variable or by setting the sdk.dir path ...` (exit 1), porque el entorno no tiene Android SDK. No se ejecutaron `assembleDebug` ni `connectedDebugAndroidTest`.
- Esta es la verificación completa de esta revisión; la compilación Android y las pruebas instrumentadas corresponden a una máquina con SDK y emulador o dispositivo.

## Seguridad y limitaciones

- **Autenticación de demostración.** La contraseña se guarda como SHA-256 de `usuario:contraseña`, sin sal ni costo configurable, y la cuenta `admin` / `admin123` está fija en el código. Es suficiente para una demo offline, no para producción. La política y el reporte responsable están en [SECURITY.md](SECURITY.md).
- **Datos solo en el dispositivo.** SQLite no está cifrada, `android:allowBackup="false"` y no hay exportación, importación ni respaldo automático. Perder el dispositivo o borrar los datos de la app implica perder el inventario.
- **Sin backend ni concurrencia multiusuario.** La app atiende un solo dispositivo; no hay sincronización, multiusuario simultáneo, sucursales ni auditoría remota.
- **Acceso a datos en el hilo principal.** Las Activities ejecutan SQLite directamente, sin repositorios, `ViewModel` ni corrutinas; el historial y los listados no están paginados. Es una deuda registrada para cuando el volumen crezca.
- **Categorías, proveedores, usuarios y roles** no tienen baja física desde la interfaz: las categorías se crean y editan, los proveedores se registran y consultan (sin edición), los usuarios se desactivan y los roles se crean o editan. Solo los productos se deshabilitan conservando su historial.
- **Alcance operativo.** Es un inventario interno: no emite boletas ni facturas del SII, no integra básculas, lectores de códigos de barras, órdenes de compra ni devoluciones parciales.
- **Pruebas.** Las 51 pruebas JVM se ejecutaron; las instrumentadas requieren un emulador o dispositivo y no forman parte de la verificación de documentación. La cobertura no tiene umbral que bloquee el build.

## Documentación

- [Arquitectura](docs/ARCHITECTURE.md): capas, modelo de datos, flujos y migraciones.
- [Decisiones de arquitectura](docs/adr/): ADR en formato MADR.
- [Seguridad](SECURITY.md): modelo de amenazas, credenciales y reporte de vulnerabilidades.
- [Contribución](CONTRIBUTING.md): puesta en marcha, reglas de cambio y checklist de PR.
- [Esquema SQL v6](docs/esquema.sql): estructura de tablas, índices y restricciones.
- [Pruebas instrumentadas](app/src/androidTest/java/com/example/sqlite/InventarioDatabaseTest.java): casos que requieren Android.
- CI y CodeQL: [`.github/workflows/ci.yml`](.github/workflows/ci.yml) y [`.github/workflows/codeql.yml`](.github/workflows/codeql.yml).

## Licencia

Distribuido bajo licencia [MIT](LICENSE). Autor: [Sokir1](https://github.com/Sokir1).

Proyecto de portafolio: el código y los datos de demostración no representan un despliegue comercial ni un sistema en producción.
