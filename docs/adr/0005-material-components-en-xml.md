---
status: accepted
date: 2026-11-29
deciders: Sokir1
consulted: []
informed: []
---

# 5. Construir la interfaz con Material Components sobre layouts XML

## Contexto y problema

La app necesita formularios (login, producto, categoría, proveedor, usuario),
listas con búsqueda, diálogos de confirmación y controles de selección. El
proyecto ya usa layouts XML, `AppCompatActivity` y la librería
`com.google.android.material:material`. La pregunta es qué sistema de UI
adoptar y si conviene migrar a Compose.

La app debe verse consistente, funcionar en modo claro/oscuro y ser accesible
en Android API 30 o superior.

## Factores de decisión

- Coherencia visual con el tema café/dorado de la marca.
- Componentes listos y accesibles (botones, campos, diálogos, switch, tabs).
- Compatibilidad con Java y con el stack de Views existente.
- Menor esfuerzo de migración para un proyecto de portafolio.
- Sin dependencias de Compose ni de un sistema de diseño propio.

## Opciones consideradas

1. **Material Components 3 sobre layouts XML** (elegida).
2. Material Components 2 o AppCompat puro.
3. Un sistema de diseño/custom views propio.
4. Jetpack Compose con Material 3.

## Resultado de la decisión

Se adopta **Material Components 1.14.0** con el tema
`Theme.Material3.DayNight.NoActionBar` (definido como `Base.Theme.SQLite` en
`values/themes.xml` y reiterado en `values-night/themes.xml`), sobre
`AppCompatActivity` y layouts XML.

Componentes usados en el código:

- `MaterialButton` y `MaterialButtonToggleGroup`.
- `TextInputEditText`, `TextInputLayout` y `MaterialAutoCompleteTextView`.
- `MaterialAlertDialogBuilder` y `MaterialSwitch`.
- Colores de marca: `primary #6D4C41`, `primary_dark #4E342E`,
  `accent #F9A825`, fondo `#FAF6F1`.
- Listas con `ListView` + `ArrayAdapter`/adapters propios; no se usa RecyclerView
  ni View Binding.

`MovimientosActivity` es la excepción: construye su UI programáticamente con
`ScrollView`, `LinearLayout`, `Spinner`, `EditText`, `Button` y colores propios.
Se mantiene por ahora, pero es una inconsistencia conocida y candidata a
migración.

### Consecuencias

- **Positivas:** componentes Material consistentes y accesibles; tema
  día/noche; menos código de UI que un sistema propio; integración directa con
  Java y XML; dependencia estable y documentada.
- **Negativas:** no se aprovechan Compose ni el estado declarativo; el tema
  nocturno repite los mismos colores en lugar de adaptarlos; no hay color
  dinámico (Material You); `findViewById` es frágil; `MovimientosActivity` no
  sigue el sistema; algunas cadenas están hardcodeadas en Java/layouts en vez
  de `strings.xml`.
- **Neutras:** `ListView` es suficiente para el volumen actual; una migración a
  RecyclerView/View Binding/Compose queda como evolución, no como requisito.

## Pros y contras de las opciones

### Material Components 3 + XML (elegida)

- **Pros:** componentes completos, tema Material 3, accesibilidad de base,
  compatible con el código Java existente.
- **Contras:** UI imperativa, `findViewById`, tema manual, sin Compose.

### Material 2 / AppCompat puro

- **Pros:** menor dependencia y más control.
- **Contras:** habría que construir o estilizar más componentes; se pierde la
  coherencia de Material 3 y los diálogos/inputs ya resueltos.

### Sistema de diseño propio

- **Pros:** identidad visual totalmente a medida.
- **Contras:** mucho esfuerzo de implementación y accesibilidad; no aporta al
  objetivo de portafolio.

### Jetpack Compose + Material 3

- **Pros:** UI declarativa, previews, estado más simple, tema dinámico.
- **Contras:** reescritura de todas las pantallas, toolchain Kotlin/Compose y
  convivencia con el código Java; el proyecto sigue el stack Views.

## Más información

- `app/src/main/res/values/themes.xml` y `values-night/themes.xml`.
- `app/src/main/res/layout/` (layouts XML de las pantallas y diálogos).
- `gradle/libs.versions.toml` (versiones de Material y AppCompat).
- `docs/ARCHITECTURE.md`, sección 2.2.
