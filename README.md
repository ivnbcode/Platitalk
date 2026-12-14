# Platitalk

Aplicación nativa de finanzas personales para Android (`com.platitalk.app`), **100% offline**, con estética **Liquid Glass minimalista** (*Porcelana* y *Grafito*), registro por voz y lenguaje natural en español, suscripciones mensuales automáticas, gráficos nativos en Jetpack Compose `Canvas`, recordatorios locales con respuesta rápida (`RemoteInput`) y respaldo CSV compatible con almacenamiento local y Google Drive (SAF).

## Descargar APK

- **[Descargar platitalk-v1.0.0.apk (1.5 MB · Android 8+)](https://github.com/ivnbcode/Platitalk/raw/main/releases/platitalk-v1.0.0.apk)**
- Archivo en el repositorio: [`releases/platitalk-v1.0.0.apk`](releases/platitalk-v1.0.0.apk)

## Stack Tecnológico

- **Lenguaje / UI:** Kotlin 2.1, Jetpack Compose, Material 3 personalizado (sin Material You).
- **Liquid Glass:** `dev.chrisbanes.haze:haze` (blur real `RenderEffect` en Android 12+ y fallback translúcido en Android 8–11) con 3 intensidades configurables (*Sutil*, *Equilibrado*, *Intenso*).
- **Persistencia:** Room (`platitalk.db`) + Jetpack DataStore.
- **Inyección de Dependencias:** Hilt + `HiltWorker`.
- **Automatización Offline:** `WorkManager` (`SubscriptionWorker`) y `AlarmManager` + `BroadcastReceiver` (`ReminderReceiver`, `QuickReplyReceiver`, `BootReceiver`).
- **Voz y NLP Offline:** `SpeechRecognizer` (`EXTRA_PREFER_OFFLINE = true`) + motor determinístico en Kotlin (`SpanishNlpParser`, `AmountParser`, `CategoryClassifier`).
- **CSV / Drive:** Storage Access Framework (`CreateDocument("text/csv")` y `OpenDocument()`) en UTF-8 con BOM (`platitalk-YYYY-MM-DD-HHmm.csv`).

## Compilación y Pruebas

```bash
# Ejecutar todas las pruebas unitarias (NLP, suscripciones, CSV, gráficos y repositorio/entidades)
./gradlew testDebugUnitTest

# Compilar APK único optimizado con R8 y shrinkResources
./gradlew assembleRelease
```

El APK generado se guarda en:
`app/build/outputs/apk/release/app-release.apk` (~1.5 MB).

Para firmar con tu propio keystore de release, define las variables de entorno:
`PLATITALK_KEYSTORE_PATH`, `PLATITALK_KEYSTORE_PASSWORD`, `PLATITALK_KEY_ALIAS` y `PLATITALK_KEY_PASSWORD`.