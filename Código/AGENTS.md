# AGENTS.md — RadarPeças

Guia de trabalho para o código em `Código/`. Revisado em 2026-11-30 com base na `main` em `e64db50`.

## 1. Projeto e fluxos

RadarPeças é o marketplace de motopeças de Cassiano Menezes e Luiz Augusto (TCC de Sistemas de Informação da UFS). O projeto usa assimetria de informação e mercados de dois lados como base. O polo da demonstração é Itabaiana/SE. O seed inclui lojas de Itabaiana e de outras cidades de Sergipe.

- **Descoberta.** A Home traz mapa Leaflet/OpenStreetMap, busca de localização e lojas próximas. A tela **Explorar Produtos** (`/busca`) filtra e ordena ofertas. O detalhe tem preço, compatibilidade, minimapa e links para WhatsApp e Google Maps. [Decisões de produto](../docs/decisoes-produto.md)
- **Motociclista.** A Garagem Virtual registra marca, modelo, ano, apelido e foto. A moto ativa contextualiza a busca por peças compatíveis. Avaliações da loja incluem nota de 1 a 5, comentário e recomendação.
- **Lojista.** O painel reúne catálogo, estoque, preço, promoções, métricas de interesse e perfil da loja. O cadastro de lojista cria usuário e loja na mesma operação.

## 2. Mapa do repositório

```text
RadarPeças/
├── README.md
├── Código/
│   ├── AGENTS.md e BACKLOG-MELHORIAS.md
│   ├── backend/
│   │   ├── RadarPecas.sln
│   │   ├── RadarPecas.Api/            # HTTP, configuração, autenticação e middleware
│   │   ├── RadarPecas.Application/    # DTOs, interfaces e serviços
│   │   ├── RadarPecas.Domain/         # entidades e enums
│   │   ├── RadarPecas.Infrastructure/ # EF Core, inicialização, seed e geocodificação
│   │   └── RadarPecas.Tests/          # xUnit, Moq e integração HTTP
│   ├── frontend/radarpecas-web/       # React, Vite, Vitest, PWA e assets
│   ├── mobile/radarpecas-android/     # Esqueleto Android nativo (Kotlin, Compose, MapLibre)
│   ├── .env.example
│   ├── rodar-radarpecas.bat
│   └── TODO.md
├── AnaliseProjeto/                    # DDL, dump, imagens e DER.mmd/DER.png
├── docs/                              # SRS, API, dados, LGPD, testes, ranking e ADRs
├── Requisitos/                        # casos de uso, protótipos e capturas históricas
└── Gerenciamento/                     # proposta de TCC, atas, cronograma e riscos
```

- Use `Código/backend/RadarPecas.sln` para build e testes dos cinco projetos. O projeto de Infrastructure inclui o DDL de `AnaliseProjeto` como `DbScripts/DB_radarPecas.sql` na saída. Preserve esse vínculo ao alterar o build ou o Dockerfile. [Solução](backend/RadarPecas.sln) · [DDL canônico](../AnaliseProjeto/DB_radarPecas.sql)
- A pasta `Código/` tem acento. Coloque os caminhos entre aspas quando o comando ou o diretório de trabalho contiverem espaços.
- Consulte os controllers, DTOs e testes para conferir contratos. O Swagger local descreve as rotas em execução. Para requisitos e decisões, use a documentação técnica e os ADRs. [API](../docs/api.md) · [SRS](../docs/srs.md) · [Dicionário de dados](../docs/dicionario-dados.md)
- Use as issues no GitHub para acompanhar o trabalho ativo. O backlog registra a auditoria e o `TODO.md` registra o planejamento do MVP. [Issues abertas](https://github.com/CassianoMn/RadarPecas/issues?q=is%3Aissue%20is%3Aopen) · [Backlog](BACKLOG-MELHORIAS.md) · [Planejamento](TODO.md)

## 3. Execução local

O backend usa ASP.NET Core `net8.0`, EF Core/Npgsql 8 e PostgreSQL 14+. O frontend usa React 19, Vite 8, TypeScript, React Router, Leaflet e Lucide. Use Node.js 24 para rodar também o Vitest. As versões efetivas estão nos `.csproj` e no `package-lock.json`. [Dependências do frontend](frontend/radarpecas-web/package-lock.json)

No Windows, `Código/rodar-radarpecas.bat` abre os terminais da API e do Vite. Inicie o PostgreSQL e configure a conexão antes. O script usa o perfil `http`, avisa se a porta local `5432` estiver indisponível e instala as dependências web se `node_modules` estiver ausente. [Script](rodar-radarpecas.bat)

Para rodar manualmente a partir da raiz:

```powershell
# Terminal da API. Use a senha do seu banco local.
$env:DATABASE_URL = 'Host=localhost;Port=5432;Database=radarPecas;Username=postgres;Password=<senha-local>'
dotnet run --project 'Código/backend/RadarPecas.Api' --launch-profile http
```

```powershell
# Outro terminal
Set-Location 'Código/frontend/radarpecas-web'
npm ci
$env:VITE_API_BASE_URL = 'http://localhost:5150/api'
npm run dev -- --port 5173 --strictPort
```

- O app fica em `http://localhost:5173`. A API fica em `http://localhost:5150`, com Swagger em `/swagger` no ambiente Development. Consulte o README para as contas demonstrativas. Use `GET /api/lojas` para obter IDs da base local. Os IDs de ofertas gerados pelo seed podem variar entre bancos. [Execução e contas do seed](../README.md)
- A API prioriza `DATABASE_URL` com string de conexão Npgsql e usa `ConnectionStrings:DefaultConnection` como alternativa. Configure o segredo com `Jwt__Secret` ao usar variáveis de ambiente do ASP.NET Core. Development já fornece configuração local. `.env.example` serve como referência. [Configuração da API](backend/RadarPecas.Api/Program.cs) · [Modelo de variáveis](.env.example)
- `GET /api/health` confirma que o HTTP responde. Confira os logs de `DatabaseInitializer` e uma rota que consulta dados, como `GET /api/lojas`, para confirmar conexão e seed. A API pode continuar rodando após um aviso na inicialização do banco. [Inicialização da API](backend/RadarPecas.Api/Program.cs)

## 4. Backend e persistência

- **Camadas.** Controllers cuidam de HTTP e autorização. As regras ficam nos serviços de Application, com acesso via `IApplicationDbContext`. Infrastructure implementa o contexto EF Core e serviços externos. Validações de entrada aparecem em DataAnnotations e nos serviços. Preserve o envelope `ApiResponse<T> { success, message, data, errors }` nas respostas de negócio. [Controllers](backend/RadarPecas.Api/Controllers) · [Serviços](backend/RadarPecas.Application/Services)
- **Auth e HTTP.** Perfis do token `MOTOCICLISTA` e `LOJISTA`. JWT Bearer HMAC-SHA256 expira em 24h por padrão e usa `ClockSkew` zero. As claims identificam usuário, e-mail, nome, papel e, quando aplicável, loja. `SegurancaValidacao` exige senha de ao menos oito caracteres com letra e número, com hash BCrypt. Credenciais inválidas retornam 401, e os serviços verificam a posse de loja/estoque. Consulte `ApiControllerResultExtensions` para os mapeamentos de 403, 404 e 422. [Autenticação](backend/RadarPecas.Application/Services/AuthService.cs) · [Mapeamento HTTP](backend/RadarPecas.Api/Controllers/ApiControllerResultExtensions.cs)
- **Pipeline.** CORS usa `Cors:AllowedOrigins`. `GlobalExceptionMiddleware` trata falhas, e Serilog registra requisições. As políticas `busca` e `metricas` limitam as rotas que as adotam a 60 e 120 requisições por minuto, respectivamente. [Program.cs](backend/RadarPecas.Api/Program.cs)
- **DDL e seed.** `DatabaseInitializer` aplica o DDL quando a tabela `usuarios` está ausente, verifica índices e executa o seed. As nove tabelas cobrem usuários, lojas, garagem, modelos, peças, compatibilidades, estoque, avaliações e métricas de oferta. Para mudanças de schema, siga o ADR de DDL canônico com evolução explícita. [Dados](../docs/dicionario-dados.md) · [ADR de schema](../docs/adr/002-schema-sql-vs-ef-migrations.md)
- **Busca geográfica.** O PostgreSQL usa coordenadas `DECIMAL`, bounding box e Haversine em SQL. A busca aplica filtros, ordenação e paginação no banco e usa `ILIKE` com índices `pg_trgm` para busca textual. `GET /lojas` retorna lista simples para o mapa. O catálogo usa `GET /lojas/paginadas`. O ranking pondera preço (35%), distância (30%), avaliação (20%) e promoção vigente (15%), após os filtros de compatibilidade e estoque. [ADR de geolocalização](../docs/adr/001-geolocalizacao-haversine-vs-postgis.md) · [Fórmula](../docs/ranking-busca.md)
- **Endereços.** `NominatimGeocodingService` normaliza abreviações, usa filtro de país e pode recorrer ao Photon para localizar logradouro. O seed corrige coordenadas de lojas demonstrativas que ainda conservam a localização original e preserva endereços editados. [Geocodificação](backend/RadarPecas.Infrastructure/Services/NominatimGeocodingService.cs) · [Seed](backend/RadarPecas.Infrastructure/Data/DatabaseSeeder.cs)
- **Modelos e Garagem.** O seed é incremental. Contas autenticadas podem cadastrar marca e modelo. O serviço reaproveita registros equivalentes e serializa as escritas concorrentes do catálogo no PostgreSQL. Na Garagem, a faixa global vai de 1950 ao ano UTC atual + 2, com margem de 15 anos antes do início e 5 após o fim do modelo. A compatibilidade de peças aplica tolerância de 5 anos em cada extremidade quando o ano está presente. [ModeloMotoService](backend/RadarPecas.Application/Services/ModeloMotoService.cs) · [GaragemService](backend/RadarPecas.Application/Services/GaragemService.cs) · [CompatibilidadeService](backend/RadarPecas.Application/Services/CompatibilidadeService.cs)
- **Métricas.** `EstatisticaService` grava views e cliques por oferta e dia. A escrita relacional usa upsert atômico. O painel agrega os registros para os indicadores. [Serviço de métricas](backend/RadarPecas.Application/Services/EstatisticaService.cs)

### Rotas principais

Caminhos relativos a `/api`. Os controllers têm a lista completa e os DTOs definem os contratos.

| Área | Entradas principais |
|---|---|
| Auth | `POST /auth/login`, `POST /auth/refresh`, `POST /auth/register-motociclista`, `POST /auth/register-lojista`, `GET /auth/me`, `PUT /auth/profile` |
| Lojas | `GET /lojas`, `GET /lojas/paginadas`, `GET /lojas/{id}`, `GET /lojas/minha-loja`, `PUT /lojas/{id}`, `GET /lojas/{id}/estoque` e `GET /lojas/{id}/dashboard` |
| Avaliações | `GET /lojas/{id}/avaliacoes` e `POST /lojas/{id}/avaliacoes` |
| Peças | `GET /pecas`, `GET /pecas/categorias`, `GET /pecas/{id}` e `POST /pecas/{id}/compatibilidades` |
| Estoque e ofertas | `GET /estoque/{id}`, CRUD lojista de estoque, `PUT /estoque/{id}/promocao`, `GET /ofertas/{id}`, `POST /ofertas/{id}/visualizacao` e `POST /ofertas/{id}/clique` |
| Busca e localização | `GET /busca` e `GET /geocoding/sugestoes` |
| Garagem e modelos | CRUD autenticado em `/garagem`, consultas em `/modelos-moto` e `/modelos-moto/marcas`, `POST /modelos-moto` com autenticação |

## 5. Frontend

- **Navegação e estado.** `main.tsx` carrega `App.tsx`, `Layout` e as rotas. `RequireAuth` protege Garagem, Perfil e Avaliar Loja. `RequireLojista` protege o painel. `AuthContext` gerencia sessão e perfil. `ActiveMotoContext` persiste a seleção em `radarpecas:active_moto:<userId>`. [Rotas](frontend/radarpecas-web/src/App.tsx) · [Contexto da moto ativa](frontend/radarpecas-web/src/context/ActiveMotoContext.tsx)
- **Cliente HTTP.** Use `src/lib/api.ts` para `fetch`, envelope, `ApiError` e JWT. `VITE_API_BASE_URL` define a base e o padrão é `http://localhost:5150/api`. A opção **Lembrar-me** escolhe `localStorage` ou `sessionStorage` para a chave `radarpecas:token`. A alteração de senha autenticada fica em Perfil. **Esqueceu a senha?** abre orientação na própria tela. [Cliente da API](frontend/radarpecas-web/src/lib/api.ts) · [Login](frontend/radarpecas-web/src/pages/LoginPage.tsx)
- **PWA.** `vite.config.ts` configura proxy `/api`, CSP, precache e cache de rotas públicas. Requisições de API autenticadas usam `cache: 'no-store'` e `NetworkOnly` no Workbox. A ativação do service worker remove caches antigos da API com `public/limpar-cache-api.js`. Para reproduzir comportamento de cache, teste uma build com service worker ativo. [Configuração do Vite](frontend/radarpecas-web/vite.config.ts) · [Limpeza de cache](frontend/radarpecas-web/public/limpar-cache-api.js)
- **Componentes.** Reutilize os elementos base de `components/ui.tsx`, estilos de `index.css`, ícones Lucide e `SmartImage`. Os formatadores estão em `lib/formatters.ts` e os limites de ano em `lib/modelosMoto.ts`. Navegação inferior e filtros em painel atendem o layout móvel. [Componentes](frontend/radarpecas-web/src/components) · [Estilos](frontend/radarpecas-web/src/index.css)

| Rota | Ponto de entrada |
|---|---|
| `/` | `HomePage` e `MapaExplorar` para mapa, localização, lojas e categorias |
| `/login` e `/cadastro` | `LoginPage` e `CadastroPage` para acesso e cadastro dos dois perfis |
| `/busca` | `BuscaPage` e `FiltrosOfertas` para **Explorar Produtos**, GPS, promoções, compatibilidade e paginação |
| `/lojas` e `/lojas/:id` | `LojasPage` para catálogo paginado e `LojaDetalhesPage` para contato, estoque e avaliações |
| `/ofertas/:id` | `OfertaDetalhesPage` e `MiniMapaLoja` para detalhe e contato com a loja |
| `/garagem` e `/garagem/adicionar` | `GaragemPage` e `AdicionarMotoPage` para seleção, edição, remoção e cadastro de moto, inclusive marca/modelo próprios |
| `/lojas/:id/avaliar` e `/perfil` | `AvaliarLojaPage` e `PerfilPage` |
| `/lojista` | `LojistaPage` orquestra sete abas implementadas em `pages/lojista/` |

O painel mantém as abas **Resumo**, **Estoque e Preços**, **Ofertas Ativas**, **Mais Procurados** e **Perfil da Loja**. **Novo Produto** e **Criar Nova Oferta** abrem a partir das ações do painel. Mantenha a coordenação de requisições em `LojistaPage` e a interface de cada aba no respectivo componente. [Painel](frontend/radarpecas-web/src/pages/LojistaPage.tsx) · [Abas](frontend/radarpecas-web/src/pages/lojista)

## 6. Testes e verificação

Da raiz, rode o backend com:

```powershell
dotnet test 'Código/backend/RadarPecas.sln'
```

Em `Código/frontend/radarpecas-web`, com as dependências instaladas:

```powershell
npm test
npm run lint
npm run build
```

- Na revisão de 2026-11-30, o backend passou em 81 testes (incluindo `POST /api/auth/refresh` e assets `/seed/*.webp` para mobile) e o frontend passou em 9 testes. O esqueleto Android em `Código/mobile/radarpecas-android/` usa Gradle/Kotlin/Compose + MapLibre e pode ser verificado com `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug`. [Testes da API](backend/RadarPecas.Tests) · [Vitest](frontend/radarpecas-web/vitest.config.ts) · [Blueprint Android](../docs/mobile-android.md)
- O frontend também oferece `npm run typecheck` para verificar tipos, `npm run format` para formatar `src/` e `npm run lighthouse` para a auditoria de desempenho. [Scripts npm](frontend/radarpecas-web/package.json) · [Plano de testes](../docs/plano-de-testes.md)
- Para validar cache do PWA, mantenha a API local na porta 5150. No diretório web, defina `$env:VITE_API_BASE_URL = '/api'`, rode `npm run build` e `npm run preview -- --port 4173 --strictPort`. Confirme que o service worker controla a página. Teste criar, editar e remover moto sem recarregar quando a mudança afetar a Garagem. [Configuração do PWA](frontend/radarpecas-web/vite.config.ts)
- Ao alterar SQL, geolocalização, seed ou concorrência, valide também com PostgreSQL isolado. Informe no resultado o que foi conferido no banco real, no navegador e pelas suítes automatizadas. [Plano de testes](../docs/plano-de-testes.md)

## 7. Git

- A branch principal é `main`. Use branch por issue, Conventional Commits e uma PR por issue com `resolves #N`. O projeto usa merge commit na `main`.
- `AGENTS.md` (atalho na raiz), `Código/AGENTS.md` e `Código/BACKLOG-MELHORIAS.md` são os guias versionados. Mantenha eventuais atalhos locais (como `BACKLOG-MELHORIAS.md` na raiz) e os arquivos `.env`, `bin/`, `obj/`, `node_modules/` e `dist/` fora dos commits.
