# CALLILATHE X — Dependencies & Licensing Inventory (`2.0-rc1`)

- **Application ID**: `com.cristofleur.callilathe`
- **Build Target**: `compileSdk = 36`, `targetSdk = 36`, `minSdk = 24`
- **Zero New Third-Party Dependencies**: Phases **E02–E10** added **zero** external Maven/Gradle libraries, ad SDKs, analytics SDKs, or cloud SDKs. All new imaging, vector, PDF, CSV, SVG, shader, and automation engines use pure Kotlin + built-in Android SDK APIs.

## 1. Active Runtime Dependencies (`app/build.gradle.kts`)

| Dependency | Version | License | Purpose |
| --- | --- | --- | --- |
| `androidx.compose:compose-bom` (ui, ui-graphics, material3, icons-core, icons-extended, tooling-preview) | `2024.09.00` | Apache 2.0 | Native Jetpack Compose UI & Material 3 |
| `androidx.activity:activity-compose` | `1.10.1` | Apache 2.0 | Edge-to-edge Activity host & SAF launchers |
| `androidx.core:core-ktx` | `1.18.0` | Apache 2.0 | Core Android Kotlin extensions |
| `androidx.lifecycle:lifecycle-{runtime-ktx,runtime-compose,viewmodel-compose}` | `2.8.7` | Apache 2.0 | ViewModel & lifecycle-aware StateFlow collection |
| `androidx.room:room-{runtime,ktx,compiler}` (KSP `2.3.14`) | `2.7.0` | Apache 2.0 | Local offline SQLite persistence (`CallilatheDatabase` v4) |
| `androidx.datastore:datastore-preferences` | `1.1.7` | Apache 2.0 | Local UI, personalization & gesture-mapping preferences |
| `androidx.exifinterface:exifinterface` | `1.4.0` | Apache 2.0 | EXIF orientation parsing for imported photos |
| `org.jetbrains.kotlinx:kotlinx-coroutines-{core,android}` | `1.10.2` | Apache 2.0 | Asynchronous background DSP & DB operations |

## 2. Built-In Android SDK APIs Used by E02–E10 (No External License Required)
- `android.graphics.BitmapShader`, `android.graphics.Matrix` (`setPolyToPoly` for E10 perspective warp), `android.graphics.Path` (`Path.op` for E10 boolean ops)
- `android.graphics.BlendMode` (API 29+ `HARD_LIGHT` with `PorterDuff.Mode.OVERLAY` fallback on API 24–28)
- `android.graphics.Paint.fontVariationSettings` (API 26+ variable font axes for E06)
- `android.graphics.pdf.PdfDocument` (print-ready PDF export with bleed, crop/registration marks & title slug for E10)
- `android.util.Xml` / `org.xmlpull.v1.XmlPullParser` (SVG import for E10)
- `org.json.JSONObject` / `JSONArray` (lossless `extraFieldsJson` expansion metadata codec & blueprint serialization)

## 3. Disabled / Commented-Out Dependencies
Firebase (`firebase-bom`, `firebase-ai`, `firebase-firestore`, `firebase-auth`, `credentials`, `googleid`, `appcheck`), networking (`retrofit`, `okhttp`, `moshi`), `coil-compose`, `camera-*`, `play-services-location`, and `accompanist-permissions` remain **commented out** in `app/build.gradle.kts`. The application operates 100% offline with zero network calls, zero ads, and zero WebView usage.

## 4. Test-Only Dependencies
- `junit:junit:4.13.2` (EPL 1.0)
- `org.robolectric:robolectric:4.16.1` (MIT)
- `org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2` (Apache 2.0)
- `androidx.test:core:1.6.1`, `androidx.test.ext:junit:1.3.0`, `androidx.compose.ui:ui-test-junit4` (Apache 2.0)
