# Ohmlette

Android companion application for electronic engineers: offline engineering calculators, PCB pad/footprint workflows, and AI-assisted PDF datasheet cards.

## Features

- **Expression Calculator:** Supports engineering notation (`4k7`, `100n`), expressions (`1/(2*pi*10k*100n)`), math functions, and calculation history.
- **Units & Component Networks:** Engineering unit conversions, standard E6–E96 R/C preferred values, component markings, and nested series/parallel networks with tolerance analysis.
- **Signal, Power & RF Tools:** RC/RL filters with frequency plots, RC charging, RLC resonance, RMS, PWM, NTC thermistors with lookup table import, wire/PCB trace sizing, and RF calculations.
- **Pad & Footprint Tools:** Manual pad rows, 2D preview, editing, and Altium export preparation. See the full [list of calculators and their limits](docs/CALCULATORS.md).
- **Datasheet Cards:** Build component cards from a part number and a local PDF file or HTTPS URL, extracting component type, source text excerpts, and page references.
- **Backend Health Check:** Reachability verification and retry handling for failed checks.
- **Offline SQLite History:** Automatic local storage of datasheet cards with list view, offline detail inspection, and confirmed deletion.

All calculators and saved datasheet cards work fully offline. Running a new AI-assisted datasheet analysis requires the Python backend, an internet connection, and a Gemini API key configured in `backend/.env` (see `.env.example`). PDFs and extracted text are sent to Google Gemini. Min/typ/max values, test conditions, and absolute maximum ratings are displayed separately; source citations can be opened directly in the built-in PDF viewer, and each PDF is cached locally on the device after its first view.

Built-in templates cover diodes, resistors, capacitors, and inductors, alongside analysis caching, forced re-analysis, manual parameter overrides, and PDF Q&A with citations. Each card remains marked as unverified until the user cross-checks it against the source document — a matching text citation does not guarantee that the AI read a datasheet table accurately. The `OHMLETTE_AI=naive-bayes` mode is retained as a lightweight classifier without numerical parameter extraction.

## Running the Android App

1. Open the root `Ohmlette` folder in Android Studio and wait for Gradle Sync to complete.
2. Select the `app` run configuration and an emulator or physical device running Android 8.0+.
3. Click **Run**.

**Tech Stack:** Kotlin, Jetpack Compose / Material 3, SQLite (AGP `9.2.1`, Gradle `9.4.1`, Compose compiler `2.3.10`, `compileSdk`/`targetSdk` `37`, `minSdk` `26`). Requires Android SDK Platform 37 and Build Tools `36.0.0`, using the JDK bundled with Android Studio. The SDK path is configured in local `local.properties`.

Build and run unit tests from the project root:

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest
```

On macOS/Linux, use `./gradlew`. On Windows, if JVM tests fail due to non-ASCII (Cyrillic) characters in file paths, set `GRADLE_USER_HOME` and `OHMLETTE_BUILD_DIR` to absolute ASCII-only paths and add `--no-daemon -Pkotlin.compiler.execution.strategy=in-process`. See the [testing documentation](docs/kb/TESTING.md) for details.

## Running the Backend

Requires Python 3.11+. Run the following commands from the `backend` directory:

```powershell
python -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r requirements.txt
.\.venv\Scripts\python.exe server.py --host 127.0.0.1 --port 8000
```

For an Android emulator, set the backend URL in the **Datasheets** tab to `http://10.0.2.2:8000`. Alternatively, forward the port via Android SDK Platform-Tools:

```powershell
adb reverse tcp:8000 tcp:8000
```

After running `adb reverse`, use `http://127.0.0.1:8000` in the app (this also works for a USB-connected physical device). Keep the server running while performing new analyses. Cleartext HTTP is permitted in debug builds; the unauthenticated backend is intended only for local development and trusted networks.

## Project Structure & Development

- `app/` — Android client: Jetpack Compose UI, calculation logic, HTTP adapters, and local SQLite history.
- `app/src/main/java/ua/chyzhevskyi/ohmlette/datasheets/health/` — Domain, data, presentation, and manual DI; real/fake repositories are selected via `HealthComposition.factory(...)`.
- `backend/` — Python HTTP API, PDF parsing, Gemini integration, citation verification, and caching.
- `app/src/main/java/ua/chyzhevskyi/ohmlette/calculations/` — Pure Kotlin engineering math organized into `core`/`components`/`signals`/`sensors`/`pcb`/`rf` with zero Android dependencies.
- `app/src/main/java/ua/chyzhevskyi/ohmlette/tools/` — Calculator catalog, modes, and screens.
- `calculations/` — Initial planning directories; not yet separate Gradle modules.
- `docs/kb/` — Up-to-date implementation documentation.

Run health-check domain/controller tests without HTTP or a running backend:

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "*.HealthDomainTest" --tests "*.HealthControllerTest" --offline
```

Run backend unit tests from the `backend` directory: `.\.venv\Scripts\python.exe -m unittest -v`.

Before making changes, read the [Knowledge Base](docs/kb/README.md) and [agent guidelines](AGENTS.md). Individual sections: [architecture](docs/kb/ARCHITECTURE.md), [API](docs/kb/API.md), [AI component](docs/kb/AI.md), [testing](docs/kb/TESTING.md), and [known limitations](docs/kb/KNOWN_LIMITATIONS.md). Secrets, `local.properties`, virtual environments, and build outputs must not be committed to Git.

Math expression parser: [Keval 2.0.1](https://github.com/notKamui/Keval) (MIT License); license and artifact provenance are stored in `third_party/keval/`. The JAR is included in the repository for offline builds.
