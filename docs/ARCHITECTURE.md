# Arquitectura — Comercializadora Ángel · Inventario Android

- **Paquete:** `com.example.sqlite`
- **Base de datos:** `BD_EJEMPLO.db`, esquema `user_version = 6`
- **Última revisión:** 2026-11-29

Este documento describe la arquitectura **real** del código actual, no una
arquitectura objetivo. Donde el código no cumple una separación ideal de capas
se indica explícitamente en la sección de deuda técnica.

## 1. Contexto y alcance

La aplicación es un inventario de bodega para una comercializadora de frutos
secos, semillas y frutas deshidratadas. Corre en un único dispositivo Android,
sin backend, sin autenticación remota y sin sincronización. Toda la información
—productos, categorías, proveedores, usuarios, roles y movimientos— vive en una
base SQLite privada de la app.

El objetivo del proyecto es de portafolio: demostrar modelado relacional,
restricciones, transacciones, migraciones y una UI Android nativa coherente. No
se afirma uso comercial ni despliegue en producción.

### 1.1 Requisitos técnicos declarados

| Elemento | Configuración real |
| --- | --- |
| Lenguaje | Java, `sourceCompatibility`/`targetCompatibility` 11 |
| SDK mínimo | `minSdk 30` |
| SDK de compilación / target | `compileSdk 37`, `targetSdk 37` |
| Android Gradle Plugin | 9.3.3 |
| Gradle | 9.5.0 (wrapper con `distributionSha256Sum`) |
| JVM del daemon | Java 25 (`gradle/gradle-daemon-jvm.properties`) |
| UI | Android Views + layouts XML, AppCompat 1.8.0, Material Components 1.14.0, ConstraintLayout 2.2.2, activity-ktx 1.13.0 |
| Persistencia | `SQLiteOpenHelper` nativo, sin Room ni SQLCipher |
| Pruebas | JUnit 4.13.2 (JVM), AndroidX Test/Espresso 3.7.0 (instrumentadas) |
| Configuración Gradle | `org.gradle.configuration-cache=true`, JVM args `-Xmx2048m` |

AGP 9.3 admite como mínimo JDK 17, pero el repositorio fija el daemon en Java 25;
por eso CI configura JDK 25 y no 17/21. El wrapper se versiona con bit
ejecutable (modo 100755); el `chmod +x gradlew` de CI es idempotente y cubre
checkouts que hayan perdido el permiso.

### 1.2 Fuera de alcance

- Sincronización con el proyecto Emporio u otro backend.
- Multiusuario concurrente, servidor, API HTTP o autenticación remota.
- Cifrado de la base o de las preferencias.
- Compose, Kotlin, Room, Hilt o arquitectura MVVM formal.

## 2. Vista de capas

| Capa lógica | Componentes | Responsabilidad |
| --- | --- | --- |
| Presentación | `LoginActivity`, `ProtegidaActivity`, `MenuActivity`, `InventarioActivity`, `ProductoActivity`, `CategoriasActivity`, `ProveedoresActivity`, `MovimientosActivity`, `UsuariosActivity`, layouts XML y adapters | Capturar entrada, mostrar listas/formularios, navegar y validar lo inmediato. |
| Sesión | `SessionManager` sobre `SharedPreferences` (`sesion_bodega`) | Guardar `id_usuario`, username, nombre, `id_rol` y nombre del rol; limpiar al cerrar sesión. |
| Acceso a datos | `DBHelper extends SQLiteOpenHelper` | DDL, migraciones, consultas, validaciones de negocio, hash de contraseñas y límites transaccionales. |
| Modelo de dominio | `Categoria`, `Producto`, `Proveedor`, `Rol`, `Usuario` e `InventarioDominio` | POJOs con campos públicos; `Producto` y `Proveedor` incluyen utilidades de formato/validación. `InventarioDominio` concentra las reglas puras de unidades, stock, movimientos y SKU, sin dependencias de Android, y es la parte que se verifica en la JVM. |
| Persistencia | SQLite `BD_EJEMPLO.db` | Tablas, índices, claves foráneas, restricciones y `user_version`. |

**Caveat importante:** no existe una capa `Repository`/`DAO` separada. `DBHelper`
hace de esquema, repositorio y servicio para las cinco entidades. Las Activities
lo instancian directamente (`new DBHelper(this)`) y llaman métodos de negocio.
La separación del diagrama es lógica, no de clases. Aun así, las reglas de
negocio puras —conversión kg/gramos, rango de stock, validación de movimientos y
normalización de SKU— están extraídas en `InventarioDominio`, que `DBHelper` y
`Producto` reutilizan y que las pruebas JVM ejercitan sin emulador ni Android SDK.

```mermaid
flowchart TB
    subgraph UI["Presentación — Activities y layouts XML"]
        Login["LoginActivity<br/>(AppCompatActivity)"]
        Base["ProtegidaActivity<br/>verifica sesión y usuario activo"]
        Menu["MenuActivity"]
        Inv["InventarioActivity"]
        Prod["ProductoActivity"]
        Cat["CategoriasActivity"]
        Prov["ProveedoresActivity"]
        Mov["MovimientosActivity<br/>(UI programática)"]
        Usr["UsuariosActivity<br/>(solo ADMIN)"]
        Base -.-> Menu
        Base -.-> Inv
        Base -.-> Prod
        Base -.-> Cat
        Base -.-> Prov
        Base -.-> Mov
        Base -.-> Usr
    end

    subgraph Session["Sesión local"]
        SM["SessionManager<br/>SharedPreferences 'sesion_bodega'"]
    end

    subgraph Data["Acceso a datos"]
        Helper["DBHelper : SQLiteOpenHelper<br/>DDL · migraciones · consultas · transacciones"]
    end

    subgraph Domain["Modelo de dominio"]
        Models["Categoria · Producto · Proveedor · Rol · Usuario"]
        Dom["InventarioDominio<br/>unidades · stock · movimientos · SKU<br/>(reglas puras, sin Android)"]
    end

    subgraph Storage["Persistencia"]
        DB[("SQLite<br/>BD_EJEMPLO.db<br/>user_version = 6")]
    end

    Login --> SM
    Base --> SM
    UI --> Helper
    Helper --> Models
    Helper --> Dom
    Models --> Dom
    Helper --> DB
```

### 2.1 Responsabilidades y flujos

- **Login:** `LoginActivity` valida campos, llama a `DBHelper.autenticar()`, que
  consulta `USUARIO` activo con `JOIN ROL`, compara el hash SHA-256 y devuelve
  un `Usuario` o `null`. Si hay éxito, `SessionManager.iniciar()` guarda la
  sesión y navega a `MenuActivity` con flags `CLEAR_TASK`.
- **Guarda de sesión:** todas las pantallas posteriores heredan de
  `ProtegidaActivity`. En `onStart` comprueba que haya sesión y que el usuario
  siga activo (`DBHelper.usuarioActivo`); si no, limpia y vuelve al login.
- **Lectura de inventario:** `InventarioActivity` pide
  `DBHelper.listarProductos(filtro)`, que hace `JOIN` con `CATEGORIA`, filtra
  `activo=1` y busca por nombre o SKU con `LIKE`. El adapter muestra precio,
  stock y alerta de stock bajo.
- **Alta/edición de producto:** `ProductoActivity` arma un `Producto`, resuelve
  la categoría activa por nombre y llama a `insertarProducto` o
  `actualizarProducto`. El stock no se edita en el formulario de edición: se
  deshabilita el campo y solo cambia por movimientos.
- **Movimiento:** `MovimientosActivity` llama a `DBHelper.registrarMovimiento`,
  que actualiza stock e inserta el movimiento en una transacción (sección 4.2).
- **Baja:** la acción de baja de `ProductoActivity` (visible solo para ADMIN)
  llama a `eliminarProducto`, que hace una baja lógica (`activo=0`) y conserva
  el historial (sección 5).
- **Administración:** `UsuariosActivity` lista usuarios/roles y permite altas y
  ediciones; `CategoriasActivity` permite alta/edición y `ProveedoresActivity`
  alta/listado (la edición de proveedor no está expuesta). `MenuActivity` oculta
  el acceso a usuarios si el rol no es `ADMIN`.

### 2.2 Construcción de la UI

La mayoría de las pantallas usan layouts XML con `findViewById` (no hay View
Binding ni Compose). `LoginActivity` es la única `AppCompatActivity` directa; el
resto hereda de `ProtegidaActivity`. `MovimientosActivity` es la excepción:
construye su `ScrollView`, `LinearLayout`, `Spinner`, `EditText` y `Button`
programáticamente, con colores propios, en lugar de usar un layout XML y
componentes Material. Es una inconsistencia conocida (sección 8).

El tema es `Theme.Material3.DayNight.NoActionBar`, con colores café/dorado
definidos en `values/colors.xml` y un `values-night/themes.xml` que repite los
mismos valores. La app no usa tema dinámico de Material You.

## 3. Modelo de datos

La fuente de verdad del esquema es el DDL de `DBHelper` (`onCreate`/`onUpgrade`).
`docs/esquema.sql` es una referencia extraída de una base v6 y debe mantenerse
sincronizada manualmente.

### 3.1 Tablas

| Tabla | Propósito | Restricciones relevantes |
| --- | --- | --- |
| `CATEGORIA` | Catálogo de categorías de producto. | `id_categoria` PK autoincremental; `nombre_categoria` NOT NULL, UNIQUE con `COLLATE NOCASE`; `activo` default 1 (sin `CHECK`). |
| `PRODUCTO` | Producto con SKU, categoría, stock y precio. | `id_producto` PK; `sku_codigo` NOT NULL, UNIQUE `COLLATE NOCASE`, CHECK de longitud; `nombre` NOT NULL con CHECK; `id_categoria` FK NOT NULL; `stock_actual`/`stock_minimo` enteros ≥ 0 con CHECK de tipo; `precio_kg` entero ≥ 0; `activo` 0/1. |
| `MOVIMIENTO` | Historial de entradas y salidas. | `id_producto`, `id_usuario` FK NOT NULL; `id_proveedor` FK nullable; `tipo` ∈ `ENTRADA`, `SALIDA`, `INICIAL`; `cantidad` entero > 0 con CHECK de tipo; `fecha` TEXT con default UTC ISO-8601; `motivo` NOT NULL; CHECK que prohíbe proveedor fuera de `ENTRADA`. |
| `PROVEEDOR` | Proveedores de entradas. | `id_proveedor` PK; `rut_empresa` NOT NULL UNIQUE (sensible a mayúsculas); `razon_social` y `numero_contacto` NOT NULL; `direccion` nullable. |
| `ROL` | Roles del sistema (`ADMIN`, `BODEGUERO` y los que se creen). | `id_rol` PK; `nombre_rol` NOT NULL UNIQUE; `descripcion` nullable. |
| `USUARIO` | Cuentas locales. | `id_usuario` PK; `username` NOT NULL UNIQUE (sensible a mayúsculas); `password_hash` NOT NULL; `nombre_completo` NOT NULL; `id_rol` FK NOT NULL; `activo` default 1. |
| `persona` | Tabla del proyecto original, sin uso en la UI actual. | `id` PK; `nombre`, `apellido`, `edad` NOT NULL. Se conserva por compatibilidad histórica. |

### 3.2 Diagrama entidad-relación

```mermaid
erDiagram
    CATEGORIA ||--o{ PRODUCTO : "agrupa"
    PRODUCTO ||--o{ MOVIMIENTO : "origina"
    USUARIO ||--o{ MOVIMIENTO : "registra"
    PROVEEDOR |o--o{ MOVIMIENTO : "abastece"
    ROL ||--o{ USUARIO : "define"

    CATEGORIA {
        INTEGER id_categoria PK
        TEXT nombre_categoria UK
        TEXT descripcion
        INTEGER activo
    }

    PRODUCTO {
        INTEGER id_producto PK
        TEXT sku_codigo UK
        TEXT nombre
        TEXT descripcion
        INTEGER id_categoria FK
        INTEGER stock_actual
        INTEGER stock_minimo
        INTEGER precio_kg
        INTEGER activo
    }

    MOVIMIENTO {
        INTEGER id_movimiento PK
        INTEGER id_producto FK
        INTEGER id_usuario FK
        INTEGER id_proveedor FK
        TEXT tipo
        INTEGER cantidad
        TEXT fecha
        TEXT motivo
    }

    PROVEEDOR {
        INTEGER id_proveedor PK
        TEXT rut_empresa UK
        TEXT razon_social
        TEXT numero_contacto
        TEXT direccion
    }

    ROL {
        INTEGER id_rol PK
        TEXT nombre_rol UK
        TEXT descripcion
    }

    USUARIO {
        INTEGER id_usuario PK
        TEXT username UK
        TEXT password_hash
        TEXT nombre_completo
        INTEGER id_rol FK
        INTEGER activo
    }
```

`persona` no se incluye porque no participa en ninguna relación ni flujo de la
app. El diagrama no representa `NOT NULL`, `CHECK`, `COLLATE` ni los defaults;
esas reglas están en la tabla 3.1 y en `docs/esquema.sql`.

### 3.3 Índices y claves foráneas

- `idx_producto_categoria (id_categoria)` acelera el `JOIN` producto-categoría.
- `idx_movimiento_producto (id_producto, id_movimiento)` acelera el historial
  por producto y el orden por id.
- Las claves foráneas se activan por conexión en `DBHelper.onConfigure()` con
  `db.setForeignKeyConstraintsEnabled(true)`. No hay `ON DELETE CASCADE`: las
  entidades referenciadas no se borran físicamente.
- No hay índice explícito en `USUARIO.id_rol`, `MOVIMIENTO.id_usuario`,
  `MOVIMIENTO.id_proveedor` ni `MOVIMIENTO.fecha`; con el volumen de un
  dispositivo y un catálogo pequeño no es crítico, pero conviene revisarlo si
  crece el historial.
- SQLite no aplica tipado estricto por columna; los `CHECK(typeof(...)='integer')`
  de stock y cantidad son la defensa real para no persistir decimales por error.

## 4. Invariantes

### 4.1 Gramos enteros (unidad persistida)

El stock se guarda en **gramos enteros**, no en kilogramos decimales:

- `PRODUCTO.stock_actual`: gramos disponibles.
- `PRODUCTO.stock_minimo`: gramos del umbral de stock bajo.
- `MOVIMIENTO.cantidad`: gramos del movimiento.

La UI trabaja en kilogramos con hasta tres decimales. `DBHelper.gramos(double)`
—que delega en `InventarioDominio.gramos`— valida que el valor sea finito, no
negativo, ≤ 1.000.000.000 kg y que `kg * 1000` sea prácticamente entero
(tolerancia `0.0001`), y luego hace `Math.round`. Un valor como `0.0001` kg se
rechaza porque no representa gramos exactos. La lectura divide por `1000.0` en
`SELECT_PRODUCTO`; la presentación usa `Producto.formatoKg` (coma decimal, sin
ceros sobrantes), que a su vez delega en `InventarioDominio.formatoKg`.

Consecuencias:

- Las sumas y comparaciones de stock son exactas y no acumulan error de coma
  flotante.
- El rango de movimiento está acotado por el `UPDATE` condicional:
  `stock_actual + delta BETWEEN 0 AND 1000000000000` (10¹² gramos = 10⁹ kg).
  El `CHECK` de tabla solo exige `>= 0`; el límite superior se aplica en la
  operación de movimiento, no en un `CHECK` de columna.
- `precio_kg` es un entero en **CLP por kilogramo**, no por gramo. No se debe
  multiplicar por gramos sin dividir por 1000.
- El stock bajo se define como `stock_actual <= stock_minimo` (incluye el caso
  igual). `MenuActivity` cuenta con esa condición y la UI compara los valores
  convertidos a kg, equivalentes tras dividir ambos por 1000.

### 4.2 Transacción de movimientos

`DBHelper.registrarMovimiento` es el único camino para modificar el stock de un
producto existente. Pasos:

1. Convierte `kg` a gramos con `gramos()`; `InventarioDominio.validarMovimiento`
   rechaza cantidad 0, tipo distinto de `ENTRADA`/`SALIDA`, motivo vacío o
   proveedor en una salida, y `InventarioDominio.deltaGramos` calcula el signo
   del `UPDATE`.
2. Abre una transacción con `db.beginTransaction()`.
3. Verifica que el usuario siga activo.
4. Ejecuta un `UPDATE` condicional y atómico:

   ```sql
   UPDATE PRODUCTO
      SET stock_actual = stock_actual + ?
    WHERE id_producto = ?
      AND activo = 1
      AND stock_actual + ? BETWEEN 0 AND 1000000000000;
   ```

   El `delta` es positivo para `ENTRADA` y negativo para `SALIDA`. Si afecta a
   cero filas, lanza `IllegalArgumentException` (stock insuficiente, fuera de
   rango, producto inactivo o inexistente).
5. Inserta la fila en `MOVIMIENTO` con producto, usuario, proveedor opcional,
   tipo, cantidad en gramos y motivo.
6. Marca la transacción como exitosa y la cierra; cualquier excepción en los
   pasos 3–5 provoca rollback del `UPDATE` y del `INSERT`.

La prueba instrumentada `movimientosAtomicosYStockInsuficiente` verifica que un
intento de salida por stock insuficiente o un proveedor inválido no cambie el
stock ni agregue un movimiento.

**Invariante no reforzada por trigger:** `stock_actual` es un valor derivado del
historial, pero no hay un trigger que lo recalcule. La consistencia depende de
que toda escritura pase por `registrarMovimiento`. Una inserción/edición directa
por SQL podría desviar stock e historial. Endurecerlo (trigger o vista
calculada) es deuda técnica.

**Altas con stock inicial:** `insertarProducto` escribe `stock_actual` directo y
no crea un movimiento `INICIAL`. El tipo `INICIAL` existe en el `CHECK` de
`MOVIMIENTO`, pero no hay API que lo registre. Por eso el stock inicial de un
producto nuevo no tiene trazabilidad en el historial.

### 4.3 Fechas y motivos

- `MOVIMIENTO.fecha` se genera en SQLite con
  `strftime('%Y-%m-%dT%H:%M:%fZ','now')`: UTC, ISO-8601 con milisegundos. La UI
  lo muestra tal cual, sin convertir a hora local.
- `motivo` es obligatorio y se guarda con `trim`; no se limita su longitud.
- `tipo` se escribe como texto (`ENTRADA`/`SALIDA`); el `CHECK` rechaza otros
  valores y el código de negocio rechaza `INICIAL` en la práctica.

## 5. Bajas lógicas e historial

| Entidad | Bandera | Comportamiento |
| --- | --- | --- |
| `PRODUCTO` | `activo` 0/1 | `eliminarProducto` hace `UPDATE activo=0`; `listarProductos` y `actualizarProducto` filtran `activo=1`; `obtenerProducto` sí puede devolver inactivos. No hay borrado físico ni reactivación en la UI. |
| `CATEGORIA` | `activo` | Se siembra en 1; la UI de categorías no permite desactivar; al crear/editar producto solo se ofrecen categorías activas. |
| `USUARIO` | `activo` | `UsuariosActivity` permite activar/desactivar; `autenticar` y `usuarioActivo` exigen `activo=1`; el admin no puede desactivarse a sí mismo y no puede cambiar su propio rol. |
| `PROVEEDOR` | — | No hay borrado ni bandera; la UI permite alta y listado, y `DBHelper.actualizarProveedor` existe pero no está expuesto en pantalla. |
| `ROL` | — | No hay borrado; el nombre `ADMIN` está protegido en la UI porque el sistema lo usa para permisos. |

La baja lógica de producto es la decisión central para preservar el historial:
`MOVIMIENTO` mantiene su `id_producto` y el `JOIN` del historial sigue
mostrando el producto aunque ya no aparezca en el catálogo. También evita
romper la clave foránea.

Efectos secundarios actuales:

- Un SKU de un producto inactivo sigue ocupado por el `UNIQUE`; no se puede
  reutilizar en un producto nuevo sin editar la fila inactiva por SQL.
- No existe una pantalla para reactivar productos inactivos.
- Los reportes de inventario y stock bajo excluyen inactivos, pero el historial
  los incluye (correcto desde el punto de vista de auditoría).
- `Usuario.activo` y `Categoria.activo` no tienen el mismo tratamiento de
  auditoría que `Producto.activo`; son banderas de disponibilidad, no bajas
  históricas completas.

## 6. Migraciones y versionado del esquema

`DBHelper.DB_VERSION = 6`. `onCreate` crea la base **pasando por el esquema
heredado** y luego ejecuta `migrarInventario`; una instalación nueva también
recorre la migración v5→v6. `onUpgrade` aplica pasos incrementales según
`oldVersion`.

| `user_version` | Cambio |
| --- | --- |
| 1 | Tabla `persona` del proyecto original. |
| 2 | `ROL`, `USUARIO` y `PRODUCTO` heredado (stock `REAL` en kg, categoría como texto) + datos de ejemplo. |
| 3 | `CATEGORIA` con nombre único `NOCASE` + categorías sembradas. |
| 4 | `PROVEEDOR` + proveedores de ejemplo. |
| 5 | Reparación de `PROVEEDOR` con columnas heredadas; aborta sin borrar si el esquema es desconocido. |
| 6 | `PRODUCTO` normalizado (SKU, FK a categoría, stock entero en gramos) + `MOVIMIENTO` + índices. |

Detalles de la migración v6:

1. Crea categorías faltantes a partir de `PRODUCTO.categoria` con
   `INSERT OR IGNORE`.
2. Renombra la tabla legacy a `PRODUCTO_V5`.
3. Crea `PRODUCTO` con el esquema definitivo.
4. Copia por `id_producto`, genera SKU `printf('LEG-%06d', id_producto)`,
   resuelve `id_categoria` por nombre `NOCASE` y convierte
   `CAST(round(stock * 1000) AS INTEGER)` y el mínimo.
5. Borra la tabla temporal y crea los índices; luego crea `MOVIMIENTO`.

Las migraciones corren dentro de la transacción que administra
`SQLiteOpenHelper`: si una sentencia falla, SQLite revierte el cambio y
`user_version` no avanza. `repararTablaProveedor` se niega a continuar si no
puede mapear `rut_empresa` y `razon_social`, antes de renombrar o borrar nada;
la prueba `proveedorV4DesconocidoRevierteSinBorrar` comprueba que la tabla y sus
datos sobreviven con versión 4.

No hay `onDowngrade` ni estrategia de rollback de esquema: una base con versión
mayor que la soportada no se abre. Las migraciones son solo ascendentes.

## 7. Seguridad local

La app no declara permisos (tampoco `INTERNET`) y no tiene backend. El riesgo
principal es el acceso al archivo SQLite y la autenticación local.

- Base privada de la app, **sin cifrado propio**; con root, depuración o acceso
  forense se puede leer en texto plano.
- `android:allowBackup="false"` evita el respaldo en la nube; las reglas de
  extracción/backup son plantillas sin exclusiones explícitas para
  device-to-device.
- Contraseñas con SHA-256 de `username_en_minúsculas:password`, sin sal ni
  derivación lenta. La cuenta demo `admin`/`admin123` se siembra en `onCreate`.
- Sesión en `SharedPreferences` sin cifrar, con verificación de usuario activo
  en `ProtegidaActivity.onStart`.
- Solo `LoginActivity` está exportada; el resto declara `exported="false"`.
- La autorización por rol vive en la UI (`UsuariosActivity`, botón de baja de
  producto), no en `DBHelper`.

El detalle de reporte y la lista de riesgos residuales están en
[SECURITY.md](../SECURITY.md).

## 8. Deuda técnica y roadmap

| Prioridad | Deuda | Impacto | Camino sugerido |
| --- | --- | --- | --- |
| Alta | Acceso SQLite en el hilo principal | ANR y UI congelada con catálogos/historial grandes | Ejecutor/`LiveData` o repositorio asíncrono; no bloquear `onCreate`/`onResume`. |
| Alta | Hash SHA-256 sin sal y credenciales demo | Fuerza bruta offline y acceso con credenciales conocidas | PBKDF2/Argon2 con sal, migración al login, eliminar el seed en producción. |
| Alta | `DBHelper` monolítico (esquema, migraciones, consultas y transacciones) | Baja testabilidad y acoplamiento UI-datos | Separar DAOs/repositorio y contratos; mover reglas de negocio. |
| Alta | Autorización solo en UI | Cualquier código con `DBHelper` puede saltarse roles | Pasar el rol/usuario a la capa de datos y validar allí. |
| Media | Sin reactivación ni reutilización de SKU | Productos dados de baja quedan fuera del catálogo para siempre | Endpoint de reactivación y política de SKU explícita. |
| Media | `USUARIO.username` distingue mayúsculas, pero el hash las normaliza | Duplicados `Admin`/`admin` y login inconsistente | UNIQUE `COLLATE NOCASE` y normalización al autenticar. |
| Media | `LIKE '%texto%'` sin índice | Búsqueda por nombre/SKU con escaneo completo | Índices/FTS o búsqueda por prefijo si crece el catálogo. |
| Media | Pruebas instrumentadas fuera de CI | Regresiones de SQLite no detectadas en PR | Emulador en CI o Robolectric para la capa de datos. |
| Media | UI programática en `MovimientosActivity` | Inconsistencia visual y accesibilidad | Migrar a layout XML + Material Components. |
| Media | Sin View Binding/Compose | `findViewById` frágil y verbose | View Binding o migración gradual a Compose. |
| Baja | Tabla `persona` y tipo `INICIAL` sin uso | Esquema con ruido y stock inicial sin historial | Migración de limpieza y registrar `INICIAL` al crear producto. |
| Baja | `docs/esquema.sql` se sincroniza a mano | Deriva entre documentación y DDL | Generar el archivo desde una base v6 en un test o script. |
| Baja | `precio_kg` sin tope y stock sin CHECK superior | Valores fuera de rango por SQL directo | Añadir CHECK/validación explícita. |
| Baja | `applicationId com.example.sqlite` y sin firma release | No apto para publicación | Definir app ID, signing config y política de release. |
| Baja | Fecha UTC mostrada sin localizar | Confusión para usuarios en Chile | Formatear a zona local en la UI. |

Roadmap propuesto, sin comprometer fechas:

1. **3.0 (esta línea):** CI, CodeQL, gobernanza, arquitectura y ADR; sin cambios
   de comportamiento ni de esquema.
2. **3.1:** repositorio/DAOs, acceso asíncrono, pruebas de capa de datos y
   reactivación de productos.
3. **3.2:** endurecimiento de autenticación, eliminación del seed demo, sesión
   con expiración y exclusión explícita de datos en backup/transferencia.
4. **4.0:** exportación/respaldo cifrado; la sincronización multi-dispositivo
   queda fuera de alcance hasta resolver identidad y conflictos.

## 9. Decisiones de arquitectura (ADR)

| ADR | Decisión | Estado |
| --- | --- | --- |
| [0001](adr/0001-java-y-android-sdk-nativo.md) | Java + Android SDK nativo con Views/XML. | Aceptada |
| [0002](adr/0002-sqliteopenhelper-sql-explicito-y-migraciones.md) | `SQLiteOpenHelper` con SQL explícito y migraciones manuales. | Aceptada |
| [0003](adr/0003-stock-en-gramos-enteros.md) | Stock persistido en gramos enteros. | Aceptada |
| [0004](adr/0004-bajas-logicas-e-historial.md) | Bajas lógicas para conservar el historial. | Aceptada |
| [0005](adr/0005-material-components-en-xml.md) | Material Components sobre layouts XML. | Aceptada |

## 10. Referencias

- [`DBHelper.java`](../app/src/main/java/com/example/sqlite/DBHelper.java):
  esquema, migraciones y acceso a datos.
- [`InventarioDominio.java`](../app/src/main/java/com/example/sqlite/InventarioDominio.java):
  reglas puras de unidades, stock, movimientos y SKU, verificadas por las
  pruebas JVM de `app/src/test`.
- [`docs/esquema.sql`](esquema.sql): referencia del esquema v6.
- [`InventarioDatabaseTest.java`](../app/src/androidTest/java/com/example/sqlite/InventarioDatabaseTest.java):
  pruebas de transacciones, bajas y migraciones.
- [`README.md`](../README.md): alcance, puesta en marcha y limitaciones.
- [`CONTRIBUTING.md`](../CONTRIBUTING.md): entorno, comandos y checklist.
- [`SECURITY.md`](../SECURITY.md): reporte y postura de seguridad.
