# Vgod Security — Android Security Tooling App

A release-signed Android APK ("Vgod Security") built with Kotlin + Jetpack Compose + Chaquopy, featuring pure-Python network reconnaissance, web/API probing, and a local llama.cpp LLM assistant.

## Architecture

| Layer | Technology |
|-------|-----------|
| UI | Jetpack Compose (Material 3) |
| Python bridge | Chaquopy 17.x (Python 3.11) |
| Build | Gradle Kotlin DSL |
| LLM backend | llama.cpp via `io.github.ljcamargo:llamacpp-kotlin:0.5.3` |
| Persistence | DataStore (Preferences) for settings; Room optional |
| Native ABI | arm64-v8a only |
| minSdk / targetSdk | 26 / 34 |

## Feature Modules

1. **Recon** — Pure Python `socket` port scanning (`connect_ex()`), DNS enumeration via `socket.gethostbyname_ex()`, HTTP header grabbing via `urllib`. No `nmap`, no external binaries.
2. **Web/API Probe** — Rate-limited XSS reflection, SQLi error-based, IDOR, and SSRF probes. Requires explicit authorization confirmation.
3. **Local LLM Assistant** — llama.cpp GGUF inference inside a ViewModel with `MutableSharedFlow<LLMEvent>` streaming. Model download via OkHttp/DownloadManager with 100MB minimum size validation.
4. **Settings** — DataStore-backed: model URL, context length (1024–4096), temperature (0.1–1.0), authorization toggle, clear cached models.

## Safety Gates

- Every tool screen shows a modal "I confirm I own this target or have written authorization" dialog before execution.
- Confirmation timestamp logged to DataStore.
- No tool auto-executes on launch.
- LLM system prompt includes an authorization refusal clause.
- Web probe rate-limited to max 5 requests/second per target.

## Build Configuration

- `settings.gradle.kts`: `google()`, `mavenCentral()`, Gradle plugin portal.
- Root `build.gradle.kts`: `id("com.chaquo.python") version "17.0.0" apply false`.
- App `build.gradle.kts`: applies `com.chaquo.python`; `chaquopy { defaultConfig { version = "3.11"; pip { install("requests"); install("dnspython") } } }`; `ndk { abiFilters += "arm64-v8a" }`.
- `AndroidManifest.xml`: `INTERNET` permission, `FileProvider` for model URIs.

## Release Signing

The release APK is signed using environment variables:

```
KEYSTORE_PATH=<path to keystore>
KEYSTORE_PASSWORD=<keystore password>
KEY_ALIAS=<key alias>
KEY_PASSWORD=<key password>
```

### Keystore generation (keytool)

```bash
keytool -genkeypair -v \
  -keystore vgod-release.keystore \
  -alias vgod \
  -keyalg RSA \
  -keysize 2048 \
  -validity 10000
```

### Build command

```bash
KEYSTORE_PATH=vgod-release.keystore \
KEYSTORE_PASSWORD=<your-store-password> \
KEY_ALIAS=vgod \
KEY_PASSWORD=<your-key-password> \
./gradlew :app:assembleRelease
```

The signed APK is output at:
```
app/build/outputs/apk/release/app-release.apk
```

**Do not commit the keystore.** Add `*.keystore`, `*.jks`, and `local.properties` to `.gitignore`.

## Chaquopy Licensing Note

Chaquopy is free for open-source projects and requires a commercial license for private/proprietary repositories. See https://chaquo.com/chaquopy/ for current licensing terms.

## Verification Checklist

- [ ] APK installs on arm64-v8a device/emulator (minSdk 26+)
- [ ] Python module loads (`Python.getInstance().getModule("recon_module")`)
- [ ] Port scan succeeds on `127.0.0.1` (ports 1–1024)
- [ ] DNS enumeration returns host records
- [ ] HTTP header grab returns status + headers
- [ ] Web probe authorization gate blocks execution until confirmed
- [ ] LLM model downloads from HuggingFace GGUF URL
- [ ] Model size validation rejects files < 100MB
- [ ] LLM chat streams tokens via `MutableSharedFlow<LLMEvent.Ongoing>`
- [ ] Settings persist via DataStore (model URL, context length, temperature, require auth)
- [ ] Release APK signed with keystore from env vars

## Legal Disclaimer

This tool is for authorized security testing only. You must own the target systems or have written authorization before running any scan or probe. The authors are not responsible for misuse or damage caused by unauthorized testing. Always comply with applicable laws and regulations.
