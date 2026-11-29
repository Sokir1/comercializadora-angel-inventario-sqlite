---
status: accepted
date: 2026-11-29
deciders: Sokir1
consulted: []
informed: []
---

# 1. Usar Java y el SDK nativo de Android con Views/XML

## Contexto y problema

La aplicación es un inventario de bodega con pantallas de formulario, listas,
búsqueda, inicio de sesión y operaciones transaccionales sobre SQLite. Debe
correr en un único dispositivo Android, sin backend, y el código existente está
escrito íntegramente en Java con Activities y layouts XML.

El proyecto nació como pieza de portafolio para demostrar Android nativo y
SQLite. La pregunta es si mantener Java + SDK nativo o migrar a Kotlin/Compose
o a una tecnología multiplataforma.

## Factores de decisión

- Aprovechar el código Java existente y el conocimiento del SDK de Android.
- Acceso directo y explícito a `SQLiteOpenHelper`, cursores y transacciones.
- Mantener una UI sencilla de formularios/listas sin incorporar un runtime
  adicional.
- Demostrar en el portafolio el stack Android nativo (Activities, XML,
  Material Components).
- Minimizar dependencias y el tamaño de la APK.
- Soportar `minSdk 30` y `compileSdk 37` con las herramientas actuales.

## Opciones consideradas

1. **Java + Android SDK nativo con Views/XML** (elegida).
2. Kotlin + Jetpack Compose.
3. Kotlin + Views/XML.
4. Flutter, React Native u otra solución multiplataforma.

## Resultado de la decisión

Se mantiene **Java 11 como nivel de lenguaje** sobre el **SDK nativo de
Android**, con `AppCompatActivity`, layouts XML, `findViewById`, Material
Components y acceso directo a SQLite. No se introduce Kotlin, Compose, Hilt ni
un framework multiplataforma.

La configuración concreta es `sourceCompatibility`/`targetCompatibility` 11,
`minSdk 30`, `compileSdk`/`targetSdk` 37, AGP 9.3.3 y Gradle 9.5.0. El daemon
usa JDK 25 por la configuración del repositorio, pero el código no usa APIs de
Java posteriores a 11.

### Consecuencias

- **Positivas:** menos dependencias y toolchains; acceso transparente a SQLite;
  el código es legible para cualquier revisión de Android/Java; el APK no
  incorpora un runtime de UI adicional; la app encaja en el stack que el
  portafolio quiere mostrar.
- **Negativas:** la UI es más verbosa (`findViewById`, listeners, XML); no se
  aprovechan las ventajas de Compose (estado, composición, previews); migrar a
  Kotlin/Compose más adelante implicará reescribir pantallas; la ausencia de
  View Binding deja `findViewById` propenso a errores de tipos/IDs.
- **Neutras:** `activity-ktx` está en dependencias por el stack de AndroidX,
  pero no se escribe Kotlin; el lenguaje de la app sigue siendo Java.

## Pros y contras de las opciones

### Java + SDK nativo con Views/XML (elegida)

- **Pros:** sin capa de traducción, control total de SQLite, menos dependencias,
  alineado con el código y el objetivo del portafolio.
- **Contras:** verbosidad, UI imperativa, sin composición moderna.

### Kotlin + Jetpack Compose

- **Pros:** UI declarativa, menos boilerplate, mejor integración con estado.
- **Contras:** reescritura completa de la UI, nueva toolchain y curva de
  aprendizaje; no es necesario para el alcance actual; el acceso a SQLite
  seguiría siendo manual.

### Kotlin + Views/XML

- **Pros:** interoperabilidad con Java y sintaxis más concisa.
- **Contras:** migración sin beneficio funcional inmediato; el proyecto es
  pequeño y el objetivo es mostrar Java nativo.

### Flutter / React Native

- **Pros:** una base de código para varias plataformas.
- **Contras:** la app es Android-only y depende de APIs nativas de SQLite;
  agregaría un runtime y un puente que no aporta al objetivo del proyecto.

## Más información

- `app/build.gradle.kts` (Java 11, SDK y dependencias).
- `app/src/main/java/com/example/sqlite/` (Activities y modelos Java).
- `docs/ARCHITECTURE.md`, secciones 1 y 2.
