# BACKLOG-MELHORIAS — RadarPeças

Acompanhamento da auditoria iniciada em 2026-09-27. Revisado em 2026-11-30 com base na `main` em `e64db50`. As capturas em `Requisitos/Capturas/` registram a época em que foram feitas. Use a interface atual ao reproduzir um problema.

## Trabalho aberto no GitHub

| Issue | Assunto | Estado na revisão |
|---|---|---|
| [#51](https://github.com/CassianoMn/RadarPecas/issues/51) | Ampliar os testes integrados de API e frontend | Backlog |
| [#52](https://github.com/CassianoMn/RadarPecas/issues/52) | Substituir testes triviais por cobertura de regras de negócio | Em andamento, com [PR #54 em rascunho](https://github.com/CassianoMn/RadarPecas/pull/54) |
| [#46](https://github.com/CassianoMn/RadarPecas/issues/46) | Atualizar a documentação e a proposta para o TCC 2 | Backlog |

Consulte o GitHub antes de iniciar um item. A revisão deste arquivo reflete a `main`. Os testes e a correção de troca de sessão da PR #54 estão na branch dessa PR. [Issues abertas](https://github.com/CassianoMn/RadarPecas/issues?q=is%3Aissue%20is%3Aopen)

## Pendências da auditoria

- [ ] **Volume da lista para o mapa.** Busca e catálogo paginado já filtram e paginam no banco. A listagem simples usada na Home ainda retorna todas as lojas que passam pelos filtros. Meça o volume desse fluxo se a base de lojas crescer. [LojaService](backend/RadarPecas.Application/Services/LojaService.cs) · [HomePage](frontend/radarpecas-web/src/pages/HomePage.tsx)
- [ ] **Falhas nas consultas auxiliares do lojista.** Parte da carga do catálogo e dos modelos cai em listas vazias quando a API falha. Separe a mensagem de falha do estado de catálogo vazio ao mexer nesse fluxo. [LojistaPage](frontend/radarpecas-web/src/pages/LojistaPage.tsx)
- [ ] **Cobertura relacional e de interface.** Os testes HTTP atuais usam EF InMemory. Continue com os cenários da #51 e valide no PostgreSQL mudanças que dependam de tradução SQL, índices ou concorrência. [Issue #51](https://github.com/CassianoMn/RadarPecas/issues/51) · [Plano de testes](../docs/plano-de-testes.md)
- [ ] **Documentação para o TCC 2.** A proposta inicial, as atas, o cronograma e os arquivos técnicos estão no repositório. A próxima revisão da proposta está na #46. [Issue #46](https://github.com/CassianoMn/RadarPecas/issues/46) · [Gerenciamento](../Gerenciamento)
- [ ] **Autenticação com cookie HttpOnly.** Possibilidade futura registrada na auditoria de segurança. O cliente atual usa JWT Bearer e armazenamento local ou de sessão conforme a opção **Lembrar-me**. [Cliente HTTP](frontend/radarpecas-web/src/lib/api.ts)

## Melhorias já presentes na main

- [x] **Autenticação e autorização.** Validação de posse em loja e estoque, guarda do painel, segredo JWT obrigatório, política de senha/e-mail, CORS configurável e rate limiting. Os testes HTTP cobrem 401 e 403. [Segurança #26](https://github.com/CassianoMn/RadarPecas/issues/26) · [Testes HTTP](backend/RadarPecas.Tests/ApiIntegracaoTests.cs)
- [x] **Busca e dados geográficos.** Filtros, ranking e paginação em SQL, Haversine com bounding box e busca textual com `pg_trgm`. As decisões sobre PostGIS e evolução do schema estão em ADRs. [PR #41](https://github.com/CassianoMn/RadarPecas/pull/41) · [ADRs](../docs/adr) · [Ranking](../docs/ranking-busca.md)
- [x] **Demo e experiência de busca.** Seed concentrado em Sergipe, assets WebP locais com fallback, paginação real de lojas, faixa de paginação do estoque calculada com o total filtrado e minimapa Leaflet. A confirmação com a loja usa WhatsApp, a rota abre no Maps e **Lembrar-me** controla a persistência da sessão. [Decisões de produto](../docs/decisoes-produto.md) · [PR #41](https://github.com/CassianoMn/RadarPecas/pull/41)
- [x] **Observabilidade e consistência.** Serilog, erros HTTP de acordo com o resultado do serviço, cadastro de lojista transacional e atualização atômica de métricas. [PR #43](https://github.com/CassianoMn/RadarPecas/pull/43) · [Métricas](backend/RadarPecas.Application/Services/EstatisticaService.cs)
- [x] **Organização e testes.** Painel dividido em componentes por aba, utilitários de formatação centralizados, solução `.sln` com Tests, Vitest, build com divisão de chunks e CSP/proxy no Vite. A revisão registrou 78 testes de backend e 9 de frontend na `main`. [PR #43](https://github.com/CassianoMn/RadarPecas/pull/43) · [Guia dos agentes](AGENTS.md)
- [x] **Documentação técnica.** SRS, API, dados, LGPD e plano de testes estão em `docs/`. O DER tem fonte Mermaid e imagem PNG. O plano de testes registra a medição histórica de LCP em Slow 4G simulado. [Documentação](../docs) · [DER.mmd](../AnaliseProjeto/DER.mmd) · [Plano de testes](../docs/plano-de-testes.md)
- [x] **Localização de lojas.** Atualização das coordenadas de 14 lojas do seed com preservação de endereços editados, normalização de endereços e pino alinhado no minimapa. [PR #47](https://github.com/CassianoMn/RadarPecas/pull/47)
- [x] **Garagem e PWA.** Atualização da lista após cadastro, edição ou exclusão. Requisições autenticadas seguem pela rede e a ativação do service worker descarta os caches antigos da API. A navegação usa **Explorar Produtos**. [PR #48](https://github.com/CassianoMn/RadarPecas/pull/48)
- [x] **Catálogo de motos.** Seed incremental, novas marcas, cadastro de modelos por contas autenticadas e faixas de ano mais amplas. [PR #49](https://github.com/CassianoMn/RadarPecas/pull/49)
- [x] **Ícones e avaliações.** Ícones de interface padronizados e estado da nota e da recomendação exposto nos controles de avaliação. [PR #53](https://github.com/CassianoMn/RadarPecas/pull/53)
