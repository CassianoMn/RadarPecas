# RadarPeças Android (`radarpecas-android`)

Esqueleto nativo Android do **RadarPeças**, construído em **Kotlin + Jetpack Compose + MapLibre Native (OpenStreetMap)** e pré-configurado para consumir a API REST em produção (`https://radarpecas.onrender.com/api/`).

Para arquitetura completa, roadmap de telas e decisões técnicas, consulte [`docs/mobile-android.md`](../../../docs/mobile-android.md).

## Pré-requisitos locais

- **JDK 21** (`JAVA_HOME`)
- **Android SDK** com `compileSdk = 36` (`ANDROID_HOME` / `ANDROID_SDK_ROOT`)
- **Android Studio** (ou linha de comando via `./gradlew.bat`)

## Comandos rápidos

```powershell
cd "Código/mobile/radarpecas-android"

# Compilar APK de debug (apontando para produção no Render)
.\gradlew.bat :app:assembleDebug

# Compilar apontando para a API local (emulador -> host :5150)
.\gradlew.bat :app:assembleDebug -PapiBaseUrl=http://10.0.2.2:5150/api/

# Rodar testes unitários JVM
.\gradlew.bat :app:testDebugUnitTest

# Instalar no emulador/dispositivo conectado via adb
.\gradlew.bat :app:installDebug
```

## O que já está configurado neste esqueleto

- **Networking (`core/network/`):** Retrofit + OkHttp + `kotlinx.serialization` com timeouts de **50s** (cold start do Render), `AuthInterceptor` e renovação automática de sessão em HTTP `401` via `POST /api/auth/refresh`.
- **Segurança (`core/auth/`):** `SecureSessionStore` com criptografia **AES-256-GCM via Android Keystore** para access/refresh tokens.
- **Assets (`/seed/*.webp`):** `AssetUrlResolver` resolve caminhos relativos contra a própria origem da API (`https://radarpecas.onrender.com/seed/...`) preservando URLs HTTPS e Data URIs.
- **Mapa & GPS (`ui/components/OsmMapView.kt` + `core/location/`):** MapLibre Native 13 com tiles gratuitos OpenStreetMap (`assets/osm_style.json`) e `FusedLocationProviderClient` com fallback em Itabaiana/SE.
- **Conversões nativas (`core/intent/`):** `ExternalIntents` para abrir reserva no WhatsApp (`wa.me`) e rotas em apps de mapas (`geo:`).
