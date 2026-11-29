# Política de seguridad

Este documento describe cómo reportar vulnerabilidades y cuál es la postura de
seguridad de **Comercializadora Ángel · Inventario Android**, una aplicación
Android con persistencia exclusivamente local en SQLite.

## Alcance

Aplica al código de este repositorio: aplicación Java/Android, esquema SQLite,
migraciones, configuración de Gradle, workflows de CI y documentación. No cubre
servicios de terceros, el sistema operativo Android, el SDK de Android ni las
dependencias de AndroidX/Material, que deben reportarse a sus proyectos de
origen.

## Versiones soportadas

| Versión | Soporte | Notas |
| --- | --- | --- |
| 3.x (en desarrollo, rama principal) | Sí | Recibe correcciones de seguridad mientras sea la línea activa. |
| 1.0.x (portafolio) | No | Se conserva como referencia; no recibe parches. |

No existe una versión LTS ni un compromiso de soporte a largo plazo. Las
correcciones se aplican sobre la rama por defecto (`master`) y, cuando exista,
sobre la línea de release vigente. Los forks y copias locales no reciben
actualizaciones automáticas.

## Cómo reportar una vulnerabilidad

**No abras un issue público con detalles explotables, credenciales, datos de
usuarios ni un proof of concept.**

1. Usa **GitHub Security Advisories** en la pestaña **Security → Report a
   vulnerability** del repositorio:
   <https://github.com/Sokir1/comercializadora-angel-inventario-sqlite/security/advisories/new>.
2. Incluye, en lo posible:
   - versión, commit o rama afectada;
   - versión de Android y API del dispositivo/emulador;
   - requisitos previos (por ejemplo, dispositivo rooteado, ADB, acceso físico);
   - pasos de reproducción y resultado observado;
   - impacto realista y qué dato o límite de seguridad se ve afectado;
   - una propuesta de mitigación, si la tienes.
3. Si el formulario de advisories no estuviera disponible, abre un issue
   mínimo **sin detalles técnicos** pidiendo un canal privado y menciona a
   [@Sokir1](https://github.com/Sokir1).

Este es un proyecto de portafolio sin programa de recompensas (bug bounty). La
revisión es de mejor esfuerzo y sin SLA; se intentará acusar recibo y coordinar
la divulgación en un plazo razonable.

## Política de divulgación

- Se practica divulgación coordinada: el reporte y el arreglo se discuten en
  privado antes de publicar detalles.
- Se pide un plazo razonable antes de la divulgación pública, orientativamente
  90 días desde el acuse de recibo, ajustable si el arreglo requiere una
  migración de datos o una release de Play Store.
- Se acreditará a quien reporte si lo desea. No se solicita ni se ofrece pago.
- No se aceptan reportes generados automáticamente sin impacto demostrable,
  spam, ni pruebas que accedan a datos de terceros.

## Postura de seguridad local (SQLite)

La aplicación está diseñada para un único dispositivo, sin backend remoto ni
sincronización. Su superficie de ataque principal es el almacenamiento local y
la autenticación local, no una API de red.

### Almacenamiento

- La base `BD_EJEMPLO.db` (versión de esquema 6) se crea en el almacenamiento
  privado de la app mediante `SQLiteOpenHelper`. Queda protegida por el
  sandbox de Android, no por cifrado propio.
- **No se usa SQLCipher ni cifrado a nivel de aplicación.** En un dispositivo
  con depuración USB habilitada, root o acceso forense, la base puede leerse
  como texto plano. La protección efectiva depende del cifrado de disco y del
  bloqueo del dispositivo.
- `android:allowBackup="false"` está declarado en `AndroidManifest.xml`, por lo
  que no se genera respaldo en la nube. Las reglas `backup_rules.xml` y
  `data_extraction_rules.xml` son plantillas sin inclusiones/exclusiones
  específicas; la transferencia directa entre dispositivos (device-to-device)
  no está restringida explícitamente en esas reglas.
- La app no declara permisos, incluido `INTERNET`; no envía datos a ningún
  servidor.

### Autenticación y sesión

- Las contraseñas se guardan como SHA-256 de `username_en_minúsculas:password`
  (`DBHelper.hash`). **No hay sal por usuario ni función de derivación lenta**
  (PBKDF2/Argon2/bcrypt). Es adecuado solo para una demo; no para datos reales.
- La cuenta de demostración `admin` / `admin123` se siembra en la creación de la
  base. Debe cambiarse o eliminarse antes de cualquier uso con información
  real.
- La sesión se guarda sin cifrar en `SharedPreferences` (`sesion_bodega`) y se
  limpia al cerrar sesión. `ProtegidaActivity` verifica en `onStart` que exista
  sesión y que el usuario siga activo en SQLite.
- La autorización por rol se aplica en la interfaz: `UsuariosActivity` y la
  acción de baja de productos están restringidas a `ADMIN`. `DBHelper` no
  recibe el rol en sus métodos, así que una integración futura no debe asumir
  que la capa de datos impone permisos.

### Consultas y componentes

- Las consultas usan parámetros `?` o SQL constante; no se concatenan valores
  ingresados por el usuario en identificadores ni en cláusulas.
- Solo `LoginActivity` está exportada (launcher). El resto de las Activities
  declara `android:exported="false"`.
- Las claves foráneas se activan por conexión en `onConfigure`; las
  restricciones `CHECK`, `UNIQUE` y `NOT NULL` del esquema rechazan datos
  inválidos, pero no sustituyen la validación de negocio de `DBHelper`.

### Riesgos residuales conocidos

| Riesgo | Estado actual | Mitigación recomendada |
| --- | --- | --- |
| Base SQLite legible con root/acceso físico | Sin cifrar | Cifrado del dispositivo, no usar datos reales, evaluar SQLCipher |
| Fuerza bruta offline del hash | SHA-256 sin sal, rápido | PBKDF2/Argon2 con sal y migración al iniciar sesión |
| Credenciales demo conocidas | `admin`/`admin123` sembrada | Cambiar en el primer uso o eliminar el seed en producción |
| Sesión en SharedPreferences | Texto plano, sin expiración | Encriptar preferencias y agregar caducidad |
| Transferencia a nuevo dispositivo | Reglas de extracción sin exclusiones | Excluir base y preferencias en `dataExtractionRules.xml` |
| Permisos solo en UI | `DBHelper` no recibe el rol | Centralizar autorización en repositorio/capa de datos |
| App ID de ejemplo | `com.example.sqlite` | Definir un applicationId propio antes de publicar |

### Si vas a usar la app con datos reales

1. Cambia la contraseña de `admin` y elimina cualquier usuario de demo.
2. No uses la cuenta de demostración ni datos ficticios en producción.
3. Mantén el dispositivo bloqueado y con cifrado activo.
4. No exportes ni compartas el archivo `.db`; contiene el inventario completo.
5. Revisa y endurece `data_extraction_rules.xml` antes de distribuir la APK.
6. Firma la release con una clave propia y no publiques `local.properties`,
   keystores ni credenciales.
7. Evalúa migrar el hash de contraseñas y cifrar la base antes de manejar
   información sensible.

## Seguridad de la cadena de suministro

- El wrapper de Gradle está fijado a **Gradle 9.5.0** con
  `distributionSha256Sum` en `gradle/wrapper/gradle-wrapper.properties`.
- Las versiones de AGP y dependencias están centralizadas en
  `gradle/libs.versions.toml`.
- Los workflows de CI usan acciones oficiales por etiqueta mayor y no requieren
  secretos para compilar, ejecutar pruebas unitarias ni analizar con CodeQL.
- No se aceptan PRs que agreguen credenciales, URLs privadas, keystores o
  scripts de build ofuscados sin justificación.

Gracias por ayudar a mantener el proyecto seguro.
