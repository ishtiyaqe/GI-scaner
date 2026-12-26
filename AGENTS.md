# AGENTS.md

- Single Android module `:app`; root `build.gradle.kts` only declares plugins. Native ABI arm64-v8a only; minSdk 26 / targetSdk 34.
- Build: `./gradlew :app:assembleDebug` (or `assembleRelease` with signing env vars). Release signing requires `KEYSTORE_PATH`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`; signing config silently skipped if any missing.
- No Gradle wrapper committed; install Gradle 8.x or generate wrapper before building. No tests present (`src/test`, `src/androidTest` absent).
- Python lives in `app/src/main/python/` (`recon_module.py`, `probe_module.py`); deps installed via Chaquopy pip at build time (`requests`, `dnspython`). Invoke from Kotlin via `Python.getInstance().getModule(...)`.
- Compose compiler extension 1.5.12 with Kotlin 1.9.22; don't upgrade independently.
- `packagingOptions` pickFirsts `libc++_shared.so` and `libllama.so` — needed for llama.cpp; keep if touching native deps.
- Authorization gate (`AuthorizationGate.kt`) must gate every tool screen; don't bypass.
- Don't commit keystores, `local.properties`, or `.env`.
