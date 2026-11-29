# Comercializadora Ángel · Android Inventory

**English** · [Español](README.md)

![Java 11](https://img.shields.io/badge/Java-11-ED8B00?logo=openjdk&logoColor=white)
![Android SDK 37](https://img.shields.io/badge/Android_SDK-37-3DDC84?logo=android&logoColor=white)
![SQLite](https://img.shields.io/badge/SQLite-3-003B57?logo=sqlite&logoColor=white)
![Material Components](https://img.shields.io/badge/Material_Components-1.14.0-757575?logo=materialdesign&logoColor=white)
[![CI](https://github.com/Sokir1/comercializadora-angel-inventario-sqlite/actions/workflows/ci.yml/badge.svg)](https://github.com/Sokir1/comercializadora-angel-inventario-sqlite/actions/workflows/ci.yml)
[![CodeQL](https://github.com/Sokir1/comercializadora-angel-inventario-sqlite/actions/workflows/codeql.yml/badge.svg)](https://github.com/Sokir1/comercializadora-angel-inventario-sqlite/actions/workflows/codeql.yml)
![License MIT](https://img.shields.io/badge/license-MIT-3c873a)

An **offline** Android app for the warehouse at **Comercializadora Ángel** (Ovalle, Chile): an inventory of nuts, seeds, dried fruit and mixes, with products, categories, suppliers, users and stock-in/stock-out movements. Everything lives in a local **SQLite** database, with no backend or sync. Stock is persisted as **whole grams** so the UI can work in kilograms with three decimals without floating-point drift.

## The domain in 6 rules

1. **One-gram precision.** `stock_actual`, `stock_minimo` and `cantidad` are `INTEGER` grams. The UI captures kilograms and `InventarioDominio.gramos` requires at most three decimals, a finite value and a one-billion-kg ceiling before converting (`1.005 kg → 1005 g`). The v6 migration converts legacy balances with `CAST(round(stock * 1000) AS INTEGER)`.
2. **Case-insensitive unique SKU.** `sku_codigo` is `TEXT NOT NULL COLLATE NOCASE UNIQUE CHECK(length(trim(sku_codigo)) > 0)`: `abc` and `ABC` are the same SKU. `InventarioDominio.claveSku` reproduces that comparison —trimmed and uppercased— and detects duplicates in the pure layer.
3. **Stock and movement in one transaction.** `DBHelper.registrarMovimiento` updates the balance and then inserts the `MOVIMIENTO` row. If a validation, a reference or the stock range fails, the whole transaction is rolled back and no orphan history remains.
4. **Stock is never negative.** The update is `stock_actual = stock_actual + ?` with `BETWEEN 0 AND 1000000000000` and `activo = 1` in the `WHERE` clause; an outgoing movement larger than the balance changes nothing. The same invariant appears in `CHECK (typeof(stock_actual) = 'integer' AND stock_actual >= 0)` and in `InventarioDominio.aplicarDelta`, which also guards against `long` overflow.
5. **Logical deletes.** Disabling a product sets `activo = 0`; the row is never deleted. The catalogue only lists `activo = 1`, editing requires an active product, and the full movement history is preserved.
6. **A consistent catalogue.** A product references a category by `id_categoria` and can only be assigned an active category; renaming a category does not break its products. A supplier is optional and **only allowed on entries** (`CHECK (tipo = 'ENTRADA' OR id_proveedor IS NULL)`); the registerable movements are `ENTRADA` and `SALIDA`, with a positive amount and a mandatory reason.

The constraints live in the v6 schema ([`docs/esquema.sql`](docs/esquema.sql)) and in [`DBHelper`](app/src/main/java/com/example/sqlite/DBHelper.java); the pure, JVM-testable part is extracted into [`InventarioDominio`](app/src/main/java/com/example/sqlite/InventarioDominio.java).

## What it does

- **Sign in** with active users, keep the session in `SharedPreferences` and re-check on every screen that the user is still enabled.
- **Manage the catalogue**: create and edit products with SKU, name, description, category, price per kilo, minimum stock and initial stock; search by name or SKU.
- **Browse inventory** with the product count, low-stock count and a list that highlights pending replenishment.
- **Record movements** — stock in and out with a reason, the responsible user and an optional supplier on entries — and review the history with date, SKU, amount and user.
- **Manage categories, suppliers, users and roles** from their screens: create/edit categories, users and roles; register and view suppliers; and validate uniqueness.
- **Work offline**: the database is created in the app's private storage on first launch, with demo data.

The initial demo account is **`admin` / `admin123`**. It is a fixed example credential defined in code and must not be used with real information (see [Security and limitations](#security-and-limitations)).

## Architecture

```mermaid
flowchart LR
    subgraph UI["Presentation · Activities"]
        Login[LoginActivity]
        Base[ProtegidaActivity<br/>session + active user]
        Screens[Menu · Inventory · Product<br/>Movements · Categories<br/>Suppliers · Users]
    end

    Ses[SessionManager<br/>SharedPreferences]
    Dom[InventarioDominio<br/>pure rules]
    Db[DBHelper<br/>SQLiteOpenHelper]
    Sql[(SQLite v6<br/>stock in grams)]

    Login --> Db
    Base --> Ses
    Base --> Db
    Screens --> Db
    Screens --> Dom
    Db --> Dom
    Db --> Sql
```

There is no repository layer: each Activity opens a short-lived `DBHelper` and closes it when done. `ProtegidaActivity` centralizes the session guard: without a session, or when the user has been disabled, it clears the session and returns to login. `DBHelper` holds the schema, the v2–v6 migrations, the queries and the transactional movement write; `InventarioDominio` imports nothing from Android, which is why its rules can run on the JVM.

## Structure

| Path | Contents |
| --- | --- |
| `app/src/main/java/com/example/sqlite/` | 9 Activities (one base), 5 models, `DBHelper`, `SessionManager` and `InventarioDominio` |
| `app/src/main/res/layout/` | 12 XML screen and dialog layouts |
| `app/src/main/res/values/` | Material theme, colors and strings |
| `app/src/test/java/` | 5 pure JVM test classes (JUnit 4) |
| `app/src/androidTest/java/` | Instrumented SQLite and package tests |
| `docs/esquema.sql` | Reference v6 schema, no data |
| `gradle/libs.versions.toml` | Version catalog (AGP, JUnit, AndroidX, Material) |
| `.github/workflows/` | GitHub Actions CI and CodeQL |

## Build, run and test

Requirements: **Android Studio** compatible with **Android Gradle Plugin 9.3.3**, **Android SDK 37**, and a **JDK 25** for the Gradle daemon (the bundled wrapper is **Gradle 9.5.0**; `gradle/gradle-daemon-jvm.properties` pins that toolchain). Java compiles with *source/target* 11 and the app runs on **Android 11 (API 30)** or newer.

```bash
# Linux / macOS
chmod +x gradlew                     # idempotent: the wrapper is committed executable (100755)
export GRADLE_OPTS="-Xmx512m"        # optional: builds on low-memory machines
./gradlew test                        # JVM tests, no emulator
./gradlew connectedAndroidTest        # instrumented tests, needs emulator or device
./gradlew assembleDebug               # debug APK
```

```powershell
# Windows
.\gradlew.bat test
.\gradlew.bat connectedAndroidTest
.\gradlew.bat assembleDebug
```

The APK lands in `app/build/outputs/apk/debug/app-debug.apk`. `connectedAndroidTest` runs the same connected suite for every variant; `connectedDebugAndroidTest` is the equivalent task for `debug` only. The declared configuration is `compileSdk`/`targetSdk` 37 and `minSdk` 30.

GitHub Actions CI runs `./gradlew test`, `lint` and `assembleDebug` on every push and pull request with JDK 25 and Android SDK 37; CodeQL analyzes the Java code. Instrumented tests do not run in CI because they need an emulator or device.

To run it in the emulator: create an API 30+ device, select the `app` module and run. The SQLite database (`BD_EJEMPLO.db`, version 6) creates itself; there is nothing to import from `docs/esquema.sql`.

### JVM tests (no emulator)

`app/src/test` covers the logic that does not depend on Android. The pure classes compile and run on any JVM; `DBHelper` delegates to them so there is only one version of each rule.

| Class | What it verifies | Cases |
| --- | --- | --- |
| `UnidadesInventarioTest` | kg ↔ grams conversion, limits, comma formatting | 12 |
| `StockInvariantesTest` | Stock ceiling, deltas, negative stock, low-stock alert | 10 |
| `MovimientoSkuTest` | Types, amount, reason, supplier, normalized and unique SKU | 16 |
| `ProductoTest` | Low-stock alert and kilo/price formatting | 7 |
| `ProveedorTest` | RUT normalization and phone validation | 6 |
| **Total** | | **51** |

### Instrumented tests (require Android)

[`InventarioDatabaseTest`](app/src/androidTest/java/com/example/sqlite/InventarioDatabaseTest.java) creates temporary databases with unique names and deletes them afterwards. It verifies create, search and edit; SKU uniqueness; amounts and categories; atomic movements and insufficient stock; logical delete with history; category renaming; the v5 migration preserving ids and stock; and rejection of an unknown supplier schema without losing data. `ExampleInstrumentedTest` checks the application package.

```bash
./gradlew connectedDebugAndroidTest
```

### Verification status of this revision

**Status as of 2026-11-29**, on a Linux VPS with OpenJDK 21.0.12 and no Android SDK:

- **Pure layer:** `javac --release 11` compiled `InventarioDominio`, `Producto`, `Proveedor` and the five test classes; `org.junit.runner.JUnitCore` ran **51 tests, 0 failures** with JUnit 4.13.2.
- **Gradle:** `export GRADLE_OPTS="-Xmx512m" && ./gradlew test` downloaded Gradle 9.5.0, computed the task graph and failed in **2m 5s** with `SDK location not found. Define a valid SDK location with an ANDROID_HOME environment variable or by setting the sdk.dir path ...` (exit 1), because the environment has no Android SDK. `assembleDebug` and `connectedDebugAndroidTest` were not run.
- This is the complete verification for this revision; Android compilation and instrumented tests belong on a machine with the SDK and an emulator or device.

## Security and limitations

- **Demo authentication.** Passwords are stored as SHA-256 of `username:password`, with no salt or configurable cost, and `admin` / `admin123` is fixed in code. It is enough for an offline demo, not for production. Policy and responsible reporting are in [SECURITY.md](SECURITY.md).
- **Data stays on the device.** SQLite is not encrypted, `android:allowBackup="false"` is set, and there is no export, import or automatic backup. Losing the device or clearing app data means losing the inventory.
- **No backend or multi-user concurrency.** The app serves one device; there is no sync, simultaneous multi-user access, multi-branch operation or remote audit trail.
- **Data access on the main thread.** Activities run SQLite directly, without repositories, `ViewModel` or coroutines; history and lists are not paginated. This is recorded debt for when volume grows.
- **Categories, suppliers, users and roles** have no hard delete from the UI: categories are created and edited, suppliers are registered and viewed (not edited), users are disabled, and roles are created or edited. Only products can be disabled while keeping their history.
- **Operational scope.** This is an internal inventory: it does not issue Chilean SII receipts or invoices, and does not integrate scales, barcode scanners, purchase orders or partial returns.
- **Tests.** The 51 JVM tests were executed; instrumented tests need an emulator or device and are not part of the documentation verification. Coverage has no build-blocking threshold.

## Documentation

- [Architecture](docs/ARCHITECTURE.md): layers, data model, flows and migrations.
- [Architecture decisions](docs/adr/): ADRs in MADR format.
- [Security](SECURITY.md): threat model, credentials and vulnerability reporting.
- [Contributing](CONTRIBUTING.md): setup, change rules and PR checklist.
- [SQL schema v6](docs/esquema.sql): tables, indexes and constraints.
- [Instrumented tests](app/src/androidTest/java/com/example/sqlite/InventarioDatabaseTest.java): cases that require Android.
- CI and CodeQL: [`.github/workflows/ci.yml`](.github/workflows/ci.yml) and [`.github/workflows/codeql.yml`](.github/workflows/codeql.yml).

## License

Distributed under the [MIT](LICENSE) license. Author: [Sokir1](https://github.com/Sokir1).

Portfolio project: the code and demo data do not represent a commercial deployment or a production system.
