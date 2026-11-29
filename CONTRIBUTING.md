# Contribuir

Gracias por tu interés en **Comercializadora Ángel · Inventario Android**.
Este proyecto es una aplicación Android nativa en Java con persistencia local en
SQLite. Las contribuciones deben mantener ese alcance: sin backend remoto, sin
sincronización y sin dependencias innecesarias.

## Antes de empezar

- Busca un issue abierto o abre uno para discutir el cambio antes de escribir
  código grande (nuevas pantallas, migraciones de esquema, refactors amplios).
- Los cambios pequeños y acotados (typos, documentación, correcciones puntuales)
  pueden ir directo a un pull request.
- No reportes vulnerabilidades en issues públicos: sigue [SECURITY.md](SECURITY.md).

## Requisitos

| Herramienta | Versión / nota |
| --- | --- |
| Android Studio | Versión estable compatible con AGP 9.3.3 (o superior dentro de la misma línea). |
| JDK | **25** para el daemon de Gradle. AGP 9.3 exige mínimo 17, pero el repositorio fija 25 en `gradle/gradle-daemon-jvm.properties`; usar 25 evita que Gradle descargue un toolchain adicional. |
| Android SDK | Platform **37** y Build Tools **36.0.0** (mínimo y predeterminado de AGP 9.3). |
| Gradle | Usa el wrapper incluido (**9.5.0**). No hace falta instalar Gradle globalmente. |
| Dispositivo/emulador | Android API 30 o superior para pruebas instrumentadas. |

La app declara `minSdk 30`, `compileSdk/targetSdk 37`, Java source/target 11,
AGP 9.3.3 y Gradle 9.5.0. Si Android Studio ofrece actualizar el wrapper o AGP,
no lo hagas dentro de un PR funcional: propone la actualización por separado.

## Preparar el entorno

```bash
git clone https://github.com/Sokir1/comercializadora-angel-inventario-sqlite.git
cd comercializadora-angel-inventario-sqlite

# El wrapper se versiona con bit ejecutable (modo 100755); el chmod es idempotente.
chmod +x gradlew        # Linux/macOS, solo si el clon perdió el permiso
# En Windows usa gradlew.bat en lugar de ./gradlew
```

1. Abre la **carpeta raíz** del repositorio en Android Studio (no solo `app/`).
2. Deja que Gradle sincronice con el wrapper incluido.
3. Instala Platform 37 y Build Tools 36.0.0 desde el SDK Manager si faltan.
4. Crea un emulador API 30+ o conecta un dispositivo con depuración USB.
5. Ejecuta la configuración `app`.

No commitees `local.properties`, archivos `.idea` de estado local, keystores,
archivos `.jks`, capturas temporales ni la carpeta `build/`.

## Comandos de verificación

Ejecuta al menos estas comprobaciones antes de abrir el PR:

```bash
./gradlew test              # pruebas unitarias JVM
./gradlew lint              # Android Lint
./gradlew assembleDebug     # compila la APK de depuración
```

Salida de la APK: `app/build/outputs/apk/debug/app-debug.apk`.

Para las pruebas instrumentadas (requieren emulador o dispositivo conectado):

```bash
./gradlew connectedDebugAndroidTest
```

Las pruebas de `InventarioDatabaseTest` crean bases temporales con nombre propio
y las eliminan al terminar; no tocan la base de la app instalada. Son la
verificación real de transacciones, migraciones y bajas lógicas.

En Windows:

```powershell
./gradlew.bat test
./gradlew.bat lint
./gradlew.bat assembleDebug
./gradlew.bat connectedDebugAndroidTest
```

### Qué ejecuta CI

El workflow [`.github/workflows/ci.yml`](.github/workflows/ci.yml) ejecuta, en
cada push/PR a `master`/`main`:

1. JDK 25 (Temurin) y Android SDK 37 / Build Tools 36.0.0.
2. `./gradlew test`
3. `./gradlew lint`
4. `./gradlew assembleDebug`

Las pruebas instrumentadas **no** se ejecutan en CI porque requieren un
emulador; si tu cambio afecta SQLite, ejecuta `connectedDebugAndroidTest`
localmente y dilo en el PR. El workflow
[`.github/workflows/codeql.yml`](.github/workflows/codeql.yml) analiza Java con
CodeQL en push/PR y semanalmente.

## Estilo y convenciones

- **Java 11**: el proyecto compila con `sourceCompatibility`/`targetCompatibility`
  11 aunque el daemon use JDK 25. No uses APIs de Java posteriores a 11.
- **Idioma de UI**: textos, mensajes, categorías y documentación de usuario en
  español; nombres de clases, tablas y columnas siguen la convención existente.
- **Formato**: 4 espacios, llaves en la misma línea, nombres de clases en
  `PascalCase`, métodos/variables en `camelCase`, constantes en
  `MAYÚSCULAS_CON_GUIONES_BAJOS`.
- **Recursos**: usa `strings.xml` para textos nuevos visibles; no agregues
  cadenas hardcodeadas en layouts si son reutilizables.
- **SQL**: consultas parametrizadas con `?`; no concatenes entrada de usuario.
  Mantén el acceso a datos en `DBHelper` mientras no exista una capa de
  repositorio.
- **Hilos**: el código actual accede a SQLite desde el hilo principal. No
  agregues operaciones pesadas ni bucles de consultas en `onCreate`/`onResume`;
  si propones asincronía, hazlo en un PR separado y documentado.
- **Dependencias**: agrega versiones en `gradle/libs.versions.toml`, no
  hardcodeadas en `build.gradle.kts`. Justifica cualquier dependencia nueva.
- **Sin secretos**: nunca incluyas contraseñas, tokens, keystores, URLs privadas
  ni datos personales. La cuenta `admin/admin123` es solo de demostración.

## Cambios en la base de datos

El esquema es la parte más delicada del proyecto. Si modificas tablas, columnas,
índices o restricciones:

1. Incrementa `DB_VERSION` en `DBHelper`.
2. Agrega el paso correspondiente en `onUpgrade` sin borrar datos existentes.
3. Actualiza `docs/esquema.sql` para que refleje el esquema real.
4. Agrega o ajusta una prueba instrumentada de migración en
   `app/src/androidTest/.../InventarioDatabaseTest.java`.
5. Documenta el cambio en `CHANGELOG.md` y, si es una decisión de arquitectura,
   agrega un ADR en `docs/adr/`.
6. Verifica `PRAGMA foreign_key_check` después de migrar.

No reemplaces una tabla con `DROP TABLE` sin copiar y validar los datos. No
cambies el significado de `stock_actual`, `stock_minimo`, `cantidad` ni
`precio_kg`: el stock se persiste en **gramos enteros** y el precio en **CLP por
kilogramo**. La conversión de interfaz (kg con hasta tres decimales) vive en
`DBHelper.gramos` y `Producto.formatoKg`.

## Pull requests

### Flujo

1. Crea una rama desde `master`:
   - `feat/<tema>` para funcionalidad,
   - `fix/<tema>` para correcciones,
   - `docs/<tema>` para documentación,
   - `chore/<tema>` para build/CI.
2. Haz commits pequeños y con mensajes en imperativo que expliquen el *por qué*.
3. Sincroniza con `master` antes de pedir revisión; resuelve conflictos en tu
   rama.
4. Abre el PR contra `master` con una descripción clara: problema, solución,
   cómo lo probaste y capturas si cambia la UI.
5. No hagas merge ni push directo a `master`; espera revisión.

### Checklist del PR

- [ ] `./gradlew test` pasa.
- [ ] `./gradlew lint` no introduce errores nuevos.
- [ ] `./gradlew assembleDebug` compila.
- [ ] Si toqué SQLite, ejecuté `connectedDebugAndroidTest` y actualicé
      `docs/esquema.sql` y las pruebas de migración.
- [ ] Actualicé `CHANGELOG.md` para cambios visibles o de comportamiento.
- [ ] Agregué/actualicé un ADR si tomé una decisión de arquitectura relevante.
- [ ] No incluí secretos, credenciales, keystores, `local.properties` ni
      archivos generados.
- [ ] El cambio está acotado y no mezcla refactors no relacionados.
- [ ] La UI nueva usa Material Components/XML coherentes con el resto y tiene
      textos en español.
- [ ] Verifiqué accesibilidad básica (contraste, contenido descriptivo,
      tamaños táctiles) si toqué pantallas.
- [ ] El PR enlaza el issue o la discusión correspondiente.

## Revisión y merge

- Un cambio necesita al menos una revisión del mantenedor.
- Se prefiere squash o commits ordenados; no reescribas el historial de una rama
  compartida.
- Si CI falla por una causa externa (por ejemplo, un runner sin SDK), dilo en el
  PR con el log; no desactives el workflow para "pasar".
- Los cambios de seguridad se coordinan en privado antes de publicar detalles.

## Licencia

Al contribuir aceptas que tu aporte se distribuya bajo la licencia MIT del
proyecto ([LICENSE](LICENSE)).
