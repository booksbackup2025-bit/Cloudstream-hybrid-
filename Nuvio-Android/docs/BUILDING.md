# Building Nuvio Android via GitHub Actions

## Prerequisites

- Repository pushed to GitHub (dedicated `Rashedul0103/Nuvio-Android` recommended).
- No local Android Studio is required for debug builds.

## Debug APK Build (CI)

1. Push to `main` or `develop`, open a pull request, or manually trigger **Android CI** in the **Actions** tab.
2. The workflow (`.github/workflows/android-ci.yml`) runs:
   - JDK 17 (Temurin)
   - Gradle 8.11.1 (`gradle/actions/setup-gradle`, `cache-provider: basic`)
   - Android SDK `platforms;android-35` and `build-tools;35.0.0`
   - `clean testDebugUnitTest lintDebug assembleDebug`
   - Archive integrity check (`unzip -t`), `apksigner verify --verbose`, and `sha256sum`
3. Download `nuvio-debug-apk-<run_number>` from the workflow **Artifacts** section.
4. Reports are always uploaded as `nuvio-ci-reports-<run_number>`.

## Generating the Official Gradle Wrapper

This web workspace has no Java/Gradle runtime, so `gradle-wrapper.jar` was not fabricated. Once cloned locally (or in a devcontainer with JDK 17 + Gradle 8.11.1), run:

```bash
cd Nuvio-Android
gradle wrapper --gradle-version 8.11.1
git add gradlew gradlew.bat gradle/wrapper/gradle-wrapper.jar gradle/wrapper/gradle-wrapper.properties
git commit -m "chore: add official Gradle 8.11.1 wrapper"
```

## Release Signing

Never commit `.jks`, `.keystore`, or passwords. Store secrets in GitHub Actions:
- `NUVIO_KEYSTORE_BASE64`
- `NUVIO_KEYSTORE_PASSWORD`
- `NUVIO_KEY_ALIAS`
- `NUVIO_KEY_PASSWORD`

Do not run release signing on pull requests.
