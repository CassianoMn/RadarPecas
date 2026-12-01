# Blueprint Arquitetural — RadarPeças Android Nativo

Documento de referência técnica para o desenvolvimento do aplicativo Android nativo do **RadarPeças**, localizado em [`Código/mobile/radarpecas-android/`](../Código/mobile/radarpecas-android/).

---

## 1. Visão Geral e Integração com Produção

O aplicativo consome **diretamente a mesma API REST em produção** já utilizada pelo front-end web (Vercel):

- **API Produção (Render):** `https://radarpecas.onrender.com/api/`
- **Banco de Dados:** PostgreSQL 14+ no **Supabase** (sem duplicação de infraestrutura nem migrações extras)
- **Assets do Seed (`/seed/*.webp`):** servidos diretamente pela própria API (`RadarPecas.Api` via `SeedAssets/` mapeado em `/seed`) com `Cache-Control: public,max-age=2592000`, resolvidos automaticamente pelo `AssetUrlResolver` no app.
- **API Local (Emulador Android):** passe `-PapiBaseUrl=http://10.0.2.2:5150/api/` no Gradle (o `network_security_config.xml` libera HTTP apenas para `10.0.2.2`, `localhost` e `127.0.0.1`).

---

## 2. Stack Escolhida

| Camada | Tecnologia | Motivo |
|---|---|---|
| **Linguagem & UI** | Kotlin 2.2 + Jetpack Compose + Material 3 | UI declarativa moderna alinhada à paleta oficial (`#006375`, `#F8FAFC`, `#F59E0B`, `#DC2626`) |
| **Build** | AGP 9.1 + Gradle 9.6 (`libs.versions.toml`) | Built-in Kotlin do AGP 9, `minSdk 24`, `compileSdk 36`, `targetSdk 36` |
| **Rede & JSON** | Retrofit 2.11 + OkHttp 4.12 + `kotlinx.serialization` | Contratos tipados sem reflection, timeout de 50s (cold start do Render) e renovação automática de JWT |
| **Autenticação** | Android Keystore (`AES-256-GCM`) + `POST /api/auth/refresh` | Sessão persistente (access 24h + refresh 30 dias) sem guardar tokens em texto puro |
| **Mapa & GPS** | MapLibre Native 13 + OpenStreetMap (`asset://osm_style.json`) + `FusedLocationProviderClient` | Custo zero (sem chave/billing Google Maps) e GPS nativo com respeito à LGPD |
| **Imagens** | Coil 3 + OkHttp | Suporte nativo a WebP remoto, cache em disco e Data URIs (`data:image/...`) |
| **Conversões** | Android Intents (`wa.me` + `geo:`) | Abre WhatsApp e Google Maps/Waze nativamente após registrar `POST /api/ofertas/{id}/clique` |

---

## 3. Pontos Críticos Já Preparados na Infraestrutura

1. **Refresh Token Stateless no Back-end (`POST /api/auth/refresh`):**
   - `LoginResponse` agora inclui `refreshToken`, `expiresAtUtc` e `refreshExpiresAtUtc` (100% retrocompatível com o front-end web).
   - Tokens com `token_type = "refresh"` são rejeitados explicitamente pelo `JwtBearerEvents.OnTokenValidated` caso usados em rotas `[Authorize]`.
   - No Android, o `TokenRefreshAuthenticator` intercepta respostas `401`, renova o par de tokens de forma sincronizada (thread-safe) e repete a requisição original sem deslogar o usuário.
2. **Assets `/seed/*.webp` na Origem da API:**
   - O `RadarPecas.Api.csproj` vincula os `.webp` de `Código/frontend/radarpecas-web/public/seed/` para `SeedAssets/` (preservando fonte única no Git e no `Dockerfile`).
   - `AssetUrlResolver` converte `/seed/foo.webp` em `https://radarpecas.onrender.com/seed/foo.webp` e preserva `https://` e `data:image/...`.
3. **Resiliência ao Cold Start do Render:**
   - `NetworkModule` configura `connectTimeout`, `readTimeout` e `writeTimeout` de **50 segundos**.
   - A abertura do app consulta `GET /api/health` com indicador visual de progresso enquanto acorda a instância.
4. **Conformidade LGPD (`docs/lgpd.md`):**
   - Coordenadas do GPS (`LocationProvider`) nunca são persistidas no back-end; são enviadas apenas como query params nas buscas ativas e caem para o polo regional padrão (**Itabaiana/SE**: `-10.6850, -37.4252`) se a permissão não for concedida.

---

## 4. Estrutura do Módulo Android

```text
Código/mobile/radarpecas-android/
├── gradle/libs.versions.toml              # Catálogo centralizado de dependências
└── app/src/main/java/br/com/radarpecas/android/
    ├── RadarPecasApp.kt                   # Inicialização do MapLibre e AppContainer
    ├── MainActivity.kt                    # Edge-to-edge + RadarPecasTheme (Claro/Escuro) + RadarPecasNavApp
    ├── core/
    │   ├── auth/SecureSessionStore.kt     # Criptografia AES-256-GCM via Android Keystore
    │   ├── config/AssetUrlResolver.kt     # Resolução de /seed/*.webp, https:// e data:image
    │   ├── data/                          # Repositórios (Auth, Loja, Lojista, Oferta, Garagem)
    │   ├── di/AppContainer.kt             # Contêiner leve de dependências
    │   ├── intent/ExternalIntents.kt      # Intents nativos de WhatsApp e rota (Maps/Waze)
    │   ├── location/                      # LocationProvider (GPS + fallback Itabaiana/SE) e LocationStateHolder
    │   ├── network/                       # ApiModels, RadarPecasApi, ApiResult e NetworkModule
    │   ├── storage/ActiveMotoStore.kt     # Persistência local reativa da moto ativa
    │   └── util/                          # Formatters (BRL, km, datas, horários, anos) e ImageEncoder
    └── ui/
        ├── theme/Theme.kt                 # Material 3 Claro/Escuro automático (#006375)
        ├── components/                    # OsmMapView (GeoJSON/SymbolLayer + mini-mapa) e CommonComponents
        ├── navigation/                    # AppRoutes e RadarPecasNavApp (NavHost + BottomBar + warmup)
        └── features/
            ├── lojista/                   # Painel do Lojista (Resumo, Estoque, Ofertas, Procurados, Perfil, Novo Produto e Oferta)
            ├── mapa/                      # Mapa interativo, autocomplete de endereços, raio e bottom sheet
            ├── loja/                      # Detalhe da loja, estoque paginado e avaliações
            ├── explorar/                  # Explorar Produtos (/api/busca) com filtros e paginação infinita
            ├── oferta/                    # Detalhe da oferta, compatibilidades, mini-mapa e CTAs
            ├── garagem/                   # Garagem Virtual (CRUD, Photo Picker/câmera e criar modelo)
            └── auth/                      # Login, Cadastro (Motociclista/Lojista) e Perfil
```

---

## 5. Roadmap de Implementação

### Fase 1 — Experiência Completa do Motociclista (Issue #56 — Implementada)
- [x] **Navegação e Estado:** `RadarPecasNavApp` com `NavHost`, barra inferior (`Mapa`, `Explorar`, `Garagem`, `Perfil`), rotas de detalhe e ViewModels por feature.
- [x] **Home / Mapa Interativo e Detalhe da Loja:** pins em GeoJSON/`SymbolLayer` no MapLibre, autocomplete de endereço (`GET /api/geocoding/sugestoes`), bottom sheet da loja selecionada, filtro por raio e tela completa da loja (horários, estoque paginado e avaliações).
- [x] **Explorar Produtos (`/api/busca`):** busca textual com debounce, chips de categoria/promoção, preço máximo, raio, ordenação (`recomendados`, `menor_preco`, `maior_preco`, `menor_distancia`, `melhor_avaliacao`), paginação infinita e selo de compatibilidade com a moto ativa.
- [x] **Detalhe da Oferta (`/api/ofertas/{id}`):** imagem com Coil 3, especificações técnicas, lista de motos compatíveis, mini-mapa MapLibre e CTAs de WhatsApp/Rota registrando `/clique` (e `/visualizacao` nativa no `GET`).
- [x] **Garagem Virtual (`/api/garagem` + `/api/modelos-moto`):** seleção de moto ativa persistida localmente, CRUD completo com foto via Photo Picker/câmera (`ImageEncoder`) e criação de novos modelos.
- [x] **Auth & Avaliações:** telas de Login, Cadastro (`MOTOCICLISTA` / `LOJISTA`), Perfil (edição e troca de senha) e envio de avaliações (`POST /api/lojas/{id}/avaliacoes`).

### Fase 2 — Recursos do Lojista e Diferenciais Nativos
- [x] **Painel do Lojista Mobile (Issue #62):** Resumo/KPIs (`GET /api/lojas/{id}/dashboard`), gestão de estoque/preço/foto da peça, Ofertas Ativas e configurador de promoção, aba Mais Procurados, cadastro de novo produto e edição completa do Perfil da Loja (horários, galeria e autocomplete de endereço).
- [ ] **Leitor de Código de Barras EAN:** integração com CameraX + ML Kit Barcode Scanning vinculada ao campo `codigo_ean` de `pecas`.
- [ ] **Offline & Cache Local:** Room para cache da Garagem Virtual e buscas recentes com sincronização automática.
- [ ] **Upload de Imagens:** compressão WebP no cliente (ou futura migração para Supabase Storage).

---

## 6. Comandos de Desenvolvimento e Verificação

```powershell
# Ambiente Windows (já configurado em variáveis de usuário):
# ANDROID_HOME = %LOCALAPPDATA%\Android\Sdk
# PATH inclui platform-tools (adb), emulator e cmdline-tools\latest\bin

# Listar emuladores instalados
emulator -list-avds

# Subir emulador (exemplo)
emulator -avd Medium_Phone_API_36.1

# Compilar e testar o projeto Android
Set-Location "Código/mobile/radarpecas-android"
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug

# Compilar contra a API local na porta 5150
.\gradlew.bat :app:assembleDebug -PapiBaseUrl=http://10.0.2.2:5150/api/

# Instalar no emulador/dispositivo conectado
.\gradlew.bat :app:installDebug
```
