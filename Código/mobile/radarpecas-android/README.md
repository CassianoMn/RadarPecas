# RadarPeças Android (`radarpecas-android`)

Aplicativo Android nativo do **RadarPeças** (**Fase 1 — Experiência do Motociclista** e **Fase 2 — Módulo do Lojista**), construído em **Kotlin + Jetpack Compose (Material 3 Claro/Escuro) + MapLibre Native (OpenStreetMap)** e conectado à API REST em produção (`https://radarpecas.onrender.com/api/`).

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

## Funcionalidades implementadas (Fase 1)

- **Boas-Vindas & Onboarding (`ui/features/welcome/`, `core/storage/OnboardingStore.kt`):** apresentação em 3 slides com `HorizontalPager` (radar pulsante, Garagem Virtual e WhatsApp/Rota + LGPD) que aparece no primeiro acesso e encaminha o usuário para **Entrar**, **Criar conta gratuita** ou **Explorar sem conta** (reacessível pelo Perfil).
- **Navegação, Transições & Estado (`ui/navigation/`, `core/di/`):** `NavHost` com transições direcionais entre abas (`Mapa`, `Explorar`, `Garagem`, `Perfil`), abertura modal para autenticação, slide/escala em rotas de detalhe (`loja/{id}`, `oferta/{id}`, `garagem/*`), microinterações táteis nos cards e banner de warmup (`/api/health`) para o cold start do Render.
- **Mapa Interativo & Detalhe da Loja (`ui/features/mapa/`, `ui/features/loja/`):** MapLibre Native 13 + OpenStreetMap com pins em GeoJSON/`SymbolLayer`, GPS nativo (`FusedLocationProviderClient` + fallback Itabaiana/SE), autocomplete via `GET /api/geocoding/sugestoes`, filtro por raio, bottom sheet e tela completa da loja (horários JSONB, estoque paginado e avaliações).
- **Explorar Produtos & Detalhe da Oferta (`ui/features/explorar/`, `ui/features/oferta/`):** busca textual com debounce, categorias, promoções, preço máximo, raio, ordenação, paginação infinita, compatibilidade com a moto ativa, Coil 3 + `AssetUrlResolver` e CTAs nativos de WhatsApp (`wa.me`) e Rota (`geo:`) com registro de cliques.
- **Garagem Virtual (`ui/features/garagem/`):** CRUD de motocicletas, persistência local da moto ativa (`ActiveMotoStore`), seleção de marcas/modelos + cadastro de novo modelo (`POST /api/modelos-moto`) e fotos via Photo Picker/câmera (`ImageEncoder`).
- **Autenticação, Perfil & Avaliações (`ui/features/auth/`):** Login, Cadastro (`MOTOCICLISTA` / `LOJISTA`), edição de perfil/senha, armazenamento cifrado AES-256-GCM via Android Keystore (`SecureSessionStore`) com renovação automática via `POST /api/auth/refresh` e avaliação de lojas.

## Funcionalidades implementadas (Fase 2 — Lojista)

- **Painel do Lojista (`ui/features/lojista/`, `core/data/LojistaRepository.kt`):** aba dedicada `Painel` visível apenas para contas `LOJISTA`, atalho no Perfil e onboarding inicial para criação da loja quando necessário (`POST /api/lojas`).
- **Resumo, Estoque, Ofertas e Procurados:** KPIs clicáveis (`GET /api/lojas/{id}/dashboard`), gestão completa do inventário com ajuste rápido de estoque/preço/foto da peça (`PUT /api/estoque/{id}`, `PUT /api/pecas/{id}`, `DELETE /api/estoque/{id}`), gestão e encerramento de promoções (`PUT /api/estoque/{id}/promocao`), ranking de peças mais procuradas na região e cadastro de novos produtos (`POST /api/pecas` + `POST /api/estoque`) com multi-seleção de motos compatíveis.
- **Perfil da Loja:** edição de dados cadastrais, status `ativa`, foto de perfil e galeria via Photo Picker/câmera (`ImageEncoder`), autocomplete de endereços (`GET /api/geocoding/sugestoes`) e editor semanal de horários de funcionamento.
