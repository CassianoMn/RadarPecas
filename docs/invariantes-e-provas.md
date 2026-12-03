# Invariantes Implícitos, Provas Formais e Contraexemplos — RadarPeças

Este documento cataloga os invariantes implícitos descobertos na auditoria integral das 3 camadas do RadarPeças (**Backend .NET 8**, **Frontend Web React/TypeScript** e **App Mobile Android Kotlin/Compose**), classificando cada um como:

- **Provado** — invariante válido no código-fonte e reforçado por testes baseados em propriedades (PBT).
- **Contraexemplo encontrado e corrigido** — entrada concreta que violava o invariante; corrigido no código e blindado por PBT.
- **Contraexemplo matemático da especificação** — limitação intrínseca ao algoritmo externo (ex.: dígito verificador mod-11 da Receita Federal), demonstrada formalmente.
- **Contraexemplo legado / travado por contrato** — divergência real mantida intencionalmente por compatibilidade com dumps/migrações ou contratos já fixados pela suíte de testes existente.

---

## Resumo Executivo

| Categoria | Total | Provados | Corrigidos com Contraexemplo | Legados / Especificação |
| :--- | :---: | :---: | :---: | :---: |
| Segurança, Identidade e Sessão | 9 | 2 | 7 | 2 subcasos (`I-SEC-07b/c`) |
| Domínio: Estoque, Preços e Promoções | 5 | 0 | 5 | 0 |
| Geoespacial e Ranking | 5 | 2 | 3 | 0 |
| Catálogo, JSONB, Compatibilidade e UI | 5 | 0 | 4 | 3 subcasos (`I-CAT-02`) |
| **Total** | **24** | **4** | **19** | **5 documentados** |

---

## 1. Segurança, Identidade e Sessão

### `I-SEC-01` — Isolamento de loja inativa em superfícies públicas
- **Predicado:** $\forall l \in \text{Lojas},\; \neg l.\text{Ativa} \implies l \notin \text{RotasPublicas}(u)$ para todo $u \neq l.\text{UsuarioId}$, incluindo listagem, detalhe, busca de ofertas, detalhes de estoque, avaliações, categorias, ranking regional (`topPecas`) e registro de estatísticas.
- **Status:** **Contraexemplo encontrado e corrigido**.
- **Contraexemplos encontrados:**
  1. `EstoqueService.ObterPorIdAsync(id)` retornava o item de estoque mesmo quando `e.Loja.Ativa == false` e o solicitante não era o dono.
  2. `LojaService.ObterDashboardLojistaAsync` agregava `topPecas` regionais sem filtrar `e.Loja.Ativa == true`.
  3. `EstatisticaService` aceitava registro de visualização/clique para ofertas pertencentes a lojas inativas.
- **Correção:** Filtros explícitos `l.Ativa || l.UsuarioId == solicitanteUsuarioId` em `EstoqueService.ObterPorIdAsync`, `e.Loja.Ativa` em `topPecas` e `WHERE l.ativa = TRUE` no `INSERT ... SELECT ... ON CONFLICT` de `EstatisticaService`.
- **Verificação PBT:** `HistoricalBugsPropertyTests.LojaInativa_NuncaVazaEmRotasPublicasMasDonoMantemAcesso`.

### `I-SEC-02` — Anti-IDOR em `GaragemVirtualId` na busca
- **Predicado:** $\forall g \in \text{GaragemVirtual},\; \forall u \neq g.\text{UsuarioId}:\; \text{BuscarOfertas}(\text{GaragemVirtualId}=g.\text{Id}, u)$ não aplica nem expõe `MotoFiltroDescricao` de $g$.
- **Status:** **Contraexemplo encontrado e corrigido**.
- **Contraexemplo:** Antes da correção, `BuscaRecomendacaoService.BuscarOfertasAsync` consultava `GaragemVirtual` apenas por `g.Id == filtros.GaragemVirtualId`, permitindo que um usuário autenticado descobrisse marca/modelo/ano/apelido da motocicleta privada de outro usuário via `MotoFiltroDescricao`.
- **Correção:** Sobrecarga autenticada exige `g.UsuarioId == solicitanteUsuarioId.Value`; chamadas anônimas ignoram `GaragemVirtualId`.
- **Verificação PBT:** `HistoricalBugsPropertyTests.Seguranca_AntiIdorGaragemAutoAvaliacaoECnpjDuplicadoComMascaraDiferente`.

### `I-SEC-03` — Proibição de auto-avaliação pelo lojista
- **Predicado:** $\forall l \in \text{Lojas}:\; \text{AvaliarLoja}(l.\text{UsuarioId}, l.\text{Id}, \cdot).\text{Success} = \text{false}$.
- **Status:** **Contraexemplo encontrado e corrigido**.
- **Contraexemplo:** `AvaliacaoService.AvaliarLojaAsync` permitia que o próprio proprietário criasse avaliação nota 5 na própria loja, inflando artificialmente o score de recomendação.
- **Correção:** Validação explícita `if (loja.UsuarioId == usuarioId) return Fail(...)`, além de projeção leve que lê apenas `Usuario.Nome` (sem carregar `SenhaHash`).
- **Verificação PBT:** `HistoricalBugsPropertyTests.Seguranca_AntiIdorGaragemAutoAvaliacaoECnpjDuplicadoComMascaraDiferente`.

### `I-SEC-04` — Política unificada de força de senha
- **Predicado:** $\text{SenhaForte}(s) \iff |s| \ge 8 \;\land\; (\exists c \in s : \text{IsLetter}(c)) \;\land\; (\exists d \in s : \text{IsDigit}(d))$.
- **Status:** **Contraexemplo encontrado e corrigido**.
- **Contraexemplo:** No Android (`LoginScreen.kt:289`), `validarNovaSenha("abcdefgh", "abcdefgh")` retornava `null` (válida), divergindo do Backend e Web e causando erro 422 tardio na API.
- **Correção:** `LoginScreen.kt` alinhado à regra `length >= 8 && any(Char::isLetter) && any(Char::isDigit)`.
- **Verificação PBT:** `HistoricalBugsPropertyTests.SenhaForte_EquivaleExatamenteAOitoCaracteresComLetraEDigito`.

### `I-SEC-05` — Higienização estrita de URLs de imagem, Data URIs e `/seed/`
- **Predicado:** $\text{FotoUrlValida}(u) \implies u$ não usa esquemas executáveis (`javascript:`, `vbscript:`, `file:`, `blob:`), não contém `data:image/svg+xml`, não contém path traversal (`/seed/.`, `/seed/..`, `/seed/a/b`), tem tamanho $\le 7\text{ MB}$ e, quando `data:image/*`, possui Base64 válido e não vazio.
- **Status:** **Contraexemplo encontrado e corrigido**.
- **Contraexemplos encontrados:**
  1. `"/seed/."` passava na regex original do Backend (`SegurancaValidacao`), Web (`imageUpload.ts`) e Android (`AssetUrlResolver`).
  2. Web `imageUpload.ts` aceitava `"data:image/png;base64,"` (payload vazio) e não aceitava `image/jpg` nem preservava transparência de PNG/WebP com fallback seguro.
  3. Web `AdicionarMotoPage.tsx` persistia `URL.createObjectURL(file)` (`blob:...`), que a API rejeitava ou tornava inválido após reload.
- **Correção:** Negative lookahead `(?!\.{1,2}(?:$|\?))` em Backend e Web, guarda `path == "."` em `AssetUrlResolver.kt`, validação de Base64 e limite de 7 MB em ambos, e uso de `processarImagemUpload` em `AdicionarMotoPage.tsx`.
- **Verificação PBT:** `HistoricalBugsPropertyTests.FotoUrlValida_BloqueiaXssTraversalSvgEBase64Corrompido`, `historicalBugs.property.test.ts`, `HistoricalBugsPropertyTest.assetUrlResolverBloqueiaTraversalEOrigensExternasNoSeedFallback`.

### `I-SEC-06` — Rejeição de caracteres de controle (CRLF) em e-mails
- **Predicado:** $(\exists c \in e : \text{char.IsControl}(c)) \implies \neg\text{EmailValido}(e)$.
- **Status:** **Contraexemplo encontrado pelo PBT e corrigido**.
- **Contraexemplo:** `SegurancaValidacao.EmailValido("a@b.com\n")` retornava `true` porque `email.Trim()` removia `\n`/`\r`/`\t` antes da análise por `MailAddress`.
- **Correção:** Verificação `email.Any(char.IsControl)` executada antes do `Trim()` em `SegurancaValidacao.cs`.
- **Verificação PBT:** `HistoricalBugsPropertyTests.EmailValido_RejeitaDominiosMalformadosEEspacos`.

### `I-SEC-07` — Unicidade de CNPJ e Teorema de Detecção Mod-11
- **Predicado (unicidade):** $\forall l_1 \neq l_2 \in \text{Lojas}:\; \text{Digitos}(l_1.\text{Cnpj}) = \text{Digitos}(l_2.\text{Cnpj}) \implies \text{Rejeitado}$.
- **Status:** **Contraexemplo encontrado e corrigido (unicidade)** + **Contraexemplo matemático da especificação** + **Contraexemplo legado documentado**.
- **Descobertas:**
  1. **(Corrigido)** `LojaService` comparava `Cnpj` por igualdade textual exata, permitindo cadastrar `"11.222.333/0001-81"` e `"11222333000181"` em lojas distintas. Corrigido via `DomainHelpers.CnpjJaCadastradoAsync`.
  2. **(Contraexemplo matemático descoberto pelo PBT)** A hipótese ingênua *"alterar 1 dígito de qualquer CNPJ válido sempre produz CNPJ inválido"* é **falsa** no algoritmo oficial mod-11 da Receita Federal!
     - **Contraexemplo concreto:** `87.594.964/8890-00` e `67.594.964/8890-00` diferem apenas no 1º dígito (`8 → 6`) e **ambos são CNPJs válidos**.
     - **Prova:** No CNPJ original, $S_1 \equiv 0 \pmod{11} \implies dv_1 = 0$ e $S_2 \equiv 1 \pmod{11} \implies dv_2 = 0$. Ao alterar $d_0$ por $\Delta = -2$:
       $$\Delta S_1 = (-2)\cdot 5 = -10 \equiv +1 \pmod{11} \implies r_1' = 1 < 2 \implies dv_1' = 0$$
       $$\Delta S_2 = (-2)\cdot 6 = -12 \equiv -1 \pmod{11} \implies r_2' = 0 < 2 \implies dv_2' = 0$$
     - **Teorema provado:** Alterar qualquer dígito verificador ($i \in \{12, 13\}$) invalida **100%** dos casos; alterar qualquer dígito de dados ($i \in \{0,\dots,11\}$) invalida **100%** dos casos sempre que $dv_1 \neq 0 \lor dv_2 \neq 0$ (pois para $dv \in \{1,\dots,9\}$ o mapeamento $r \mapsto 11 - r$ é bijetivo e $\gcd(m_i, 11) = 1$).
  3. **(Legado documentado)** 19 dos 20 CNPJs de seed em `DatabaseSeeder.cs` são sintéticos e não satisfazem mod-11; preservados intencionalmente para manter compatibilidade com `dump_radarPecas.sql` e testes de migração do seeder.
- **Verificação PBT:** `HistoricalBugsPropertyTests.CnpjValido_AceitaGeradosRejeitaMutacoesERepeticoesEIgnoraMascara`.

### `I-SEC-08` — Monotonicidade de versão de sessão e preservação em falhas transitórias
- **Predicado:** Se ocorre `logout()` no instante $t_2$ enquanto uma operação `getProfile()` ou `refreshToken()` iniciada em $t_1 < t_2$ ainda está em voo, ao finalizar em $t_3 > t_2$ a sessão deve permanecer `null`. Adicionalmente, erros transitórios de rede (`IOException` / HTTP 5xx) não devem limpar a sessão local.
- **Status:** **Contraexemplo encontrado e corrigido** (Web e Android).
- **Contraexemplos encontrados:**
  1. Web `AuthContext.tsx`: `refreshUser()` lento podia sobrescrever estado após `logout()` ou deslogar o usuário em HTTP 500 / queda de internet. Corrigido com contador `authGenRef` e verificação explícita `err.status === 401 || err.status === 403`.
  2. Android `NetworkModule.kt` (`TokenRefreshAuthenticator`): `refreshApi.refreshSync()` executava `sessionStore.saveSession()` sem verificar se `logout()` ocorreu durante a chamada, podendo ressuscitar sessão encerrada; além disso, `IOException`/5xx chamava `sessionStore.clear()`. Corrigido com versionamento atômico `saveSessionIfVersionMatches` / `clearIfVersionMatches` em `SecureSessionStore` e preservação da sessão em `IOException`/5xx.
  3. Web `api.ts`: toda chamada com token envia `Authorization: Bearer <token>` e `cache: 'no-store'` (evitando vazamento em cache do Service Worker — `#44`, `94f0f91`).
- **Verificação PBT:** `historicalBugs.property.test.ts` (`api.authenticatedNoStore`) e `HistoricalBugsPropertyTest.authRepositoryLogoutNuncaEhRessuscitadoPorGetProfileEmVoo`.

### `I-SEC-09` — Neutralização de XSS em popups de mapa e CSV Injection
- **Predicado:** Para toda string arbitrária $s$, `escapeHtml(s)` não contém `<`, `>`, `"` nem `'`; toda célula CSV iniciada por `=`, `+`, `-`, `@`, `\t` ou `\r` é prefixada com `'`.
- **Status:** **Provado** (XSS unificado via `escapeHtml` em `MapaExplorar.tsx` e `MiniMapaLoja.tsx`) e **Contraexemplo encontrado e corrigido** (CSV em `LojistaPage.tsx` exportava nomes de peça sem escape de fórmulas).
- **Verificação PBT:** `historicalBugs.property.test.ts` (`formatters.escapeHtml`).

---

## 2. Domínio: Estoque, Preços e Promoções

### `I-DOM-01` — Invariante de preço promocional sob mutações de estoque
- **Predicado:** $\forall e \in \text{EstoqueLojas}:\; e.\text{EmPromocao} \implies (e.\text{PrecoPromocional} \neq \text{null} \;\land\; 0 < e.\text{PrecoPromocional} < e.\text{PrecoVenda})$.
- **Status:** **Contraexemplo encontrado e corrigido** (Backend e Android).
- **Contraexemplo:** Um item com `PrecoVenda = 100`, `EmPromocao = true`, `PrecoPromocional = 80` podia ter `AtualizarEstoqueAsync` chamado com `PrecoVenda = 70`, persistindo estado impossível (`PrecoPromocional = 80 > PrecoVenda = 70`, desconto negativo!).
- **Correção:** `EstoqueService.AtualizarEstoqueAsync` e Android `LojistaViewModel.atualizarItemEstoque` agora rejeitam `precoVenda <= precoPromocional` enquanto a promoção estiver ativa; ao desativar promoção (`!EmPromocao`), o backend limpa `PrecoPromocional`, `DataInicioPromocao` e `DataFimPromocao`. No Web (`LojistaPage.tsx`), a edição de estoque também preserva `alertaEstoqueMinimo` em vez de resetar para `5`.
- **Verificação PBT:** `HistoricalBugsPropertyTests.EstoqueEPromocao_PreservamInvariantesEmSequenciasDeMutacoesEDashboardBate`.

### `I-DOM-02` — Consistência do contador `TotalOfertasAtivas` no dashboard
- **Predicado:** $\text{Dashboard}(l).\text{TotalOfertasAtivas} = \left|\{e \in \text{Estoque}(l) : e.\text{PromocaoAtivaEm}(\text{hojeUtc})\}\right|$.
- **Status:** **Contraexemplo encontrado e corrigido**.
- **Contraexemplo:** Em `LojaService.ObterDashboardLojistaAsync`, a expressão anterior continha tautologia booleana (`e.DataFimPromocao == null || e.DataFimPromocao >= hoje` desvinculada de `e.EmPromocao` e sem verificar `e.DataInicioPromocao`), contando itens comuns sem promoção ou promoções futuras como "ofertas ativas".
- **Correção:** Unificado com `PromocaoAtivaEm(hoje)` em `EstoqueLoja` e `DomainHelpers.PromocaoEstaAtiva`.
- **Verificação PBT:** `HistoricalBugsPropertyTests.EstoqueEPromocao_PreservamInvariantesEmSequenciasDeMutacoesEDashboardBate`.

### `I-DOM-03` — Exclusão mútua temporal e ausência de deslocamento UTC (`-1 dia`)
- **Predicado:** Para toda data ISO `YYYY-MM-DD` e instante `now`:
  1. `parseIsoDateLocalEndOfDay("YYYY-MM-DD")` preserva exatamente `(year, month, day)` no fuso local (nunca recua 1 dia em UTC-3).
  2. $\neg(\text{expirada}(d, \text{hoje}) \land \text{expirandoEmBreve}(d, \text{hoje}))$.
- **Status:** **Contraexemplo encontrado e corrigido**.
- **Contraexemplos:**
  1. Web `LojistaPage.tsx` gerava datas padrão com `new Date().toISOString().slice(0, 10)` (UTC), virando para o dia seguinte após 21h no Brasil (`America/Sao_Paulo`). Corrigido com `formatLocalDateIso()`.
  2. Android `LojistaEstoqueTab.kt` e `LojistaOfertasTab.kt` exibiam `"Promoção agendada"` / `"Agendada"` para qualquer item com `!promocaoAtiva`, inclusive promoções **expiradas**. Corrigido com `isPromocaoExpirada()`.
  3. Android `LojistaViewModel` comparava strings `inicio > fim` lexicograficamente (`"2026-12-01T00:00:00Z" > "2026-12-01"` era `true` apesar do mesmo dia). Corrigido via `isoDateToEpochMillis`.
- **Verificação PBT:** `historicalBugs.property.test.ts` (`formatters.vigenciaOferta`) e `HistoricalBugsPropertyTest.vigenciaPromocaoExpiradaEExpirandoEmBreveSaoMutuamenteExclusivas`.

### `I-DOM-04` — Limites não-negativos de estoque e ausência de overflow em descontos
- **Predicado:** $q \ge 0 \land \text{alertaMin} \ge 0 \land \text{precoVenda} > 0$, e `calcularPrecoComDesconto(p, pct)` retorna valor finito em $[0, p)$ sem overflow de inteiro 32-bit.
- **Status:** **Contraexemplo encontrado e corrigido**.
- **Contraexemplos:**
  1. `EstoqueService.AtualizarEstoqueAsync` não rejeitava `AlertaEstoqueMinimo < 0`. Corrigido.
  2. Android `Formatters.calcularPrecoComDesconto(25_000_000.0, 10)` estourava `Int.MAX_VALUE` ao chamar `(raw * 100.0).roundToInt()`, retornando `21_474_836.47` em vez de `22_500_000.00`. Corrigido usando `roundToLong()`.
- **Verificação PBT:** `HistoricalBugsPropertyTest.descontoPercentualEPrecoComDescontoNuncaEstouramIntNemInvertemOrdem`.

### `I-DOM-05` — Roundtrip de formatação/parse monetário em `pt-BR`
- **Predicado:** $\forall x \in [0.01,\; 999\,999.99]:\; |\text{parseDecimalInput}(\text{formatCurrencyBrl}(x)) - x| \le 0.01$.
- **Status:** **Contraexemplo encontrado e corrigido**.
- **Contraexemplo:** `NumberFormat.getCurrencyInstance(Locale.forLanguageTag("pt-BR")).format(10.0)` retorna `"R$\u00A010,00"` (com espaço inseparável NBSP `\u00A0`). Como `parseDecimalInput` só removia espaço ASCII `' '`, retornava `null`!
- **Correção:** Remoção de `\u00A0` e `\u202F` em `Formatters.kt`.
- **Verificação PBT:** `HistoricalBugsPropertyTest.formatCurrencyBrlEParseDecimalInputFazemRoundtripSemQuebrarComNbsp`.

---

## 3. Geoespacial e Ranking

### `I-GEO-01` — Axiomas métricos do Haversine e segurança em antípodas
- **Predicado:** Para todos $x, y, z \in [-90, 90] \times [-180, 180]$:
  $$d(x, x) = 0, \qquad d(x, y) = d(y, x) \in [0, \pi R], \qquad d(x, z) \le d(x, y) + d(y, z) + \varepsilon$$
  sem `NaN` nem `OverflowException` em pares antípodas $(\varphi, \lambda)$ e $(-\varphi, \lambda \pm 180^\circ)$.
- **Status:** **Contraexemplo encontrado e corrigido**.
- **Contraexemplo:** Sem clamp em $a = \sin^2(\Delta\varphi/2) + \cos\varphi_1\cos\varphi_2\sin^2(\Delta\lambda/2)$, erros de arredondamento IEEE-754 em pontos antípodas produzem $a = 1 + 2^{-52} > 1$, fazendo `Math.Sqrt(1.0 - a)` retornar `NaN` e o cast `(decimal)distance` lançar `OverflowException`.
- **Correção:** `Math.Clamp(a, 0.0, 1.0)` em `GeolocationService.CalcularDistanciaKm`.
- **Verificação PBT:** `HistoricalBugsPropertyTests.Geolocation_HaversineSatisfazAxiomasDeMetricaEAntipodas`.

### `I-GEO-02` — Zero falsos negativos na Bounding Box esférica
- **Predicado:** $\forall c, p \in [-90, 90]\times[-180, 180],\; \forall r > 0:\; d(c, p) \le r \implies p \in \text{CalcularBoundingBox}(c, r)$.
- **Status:** **Contraexemplo encontrado e corrigido**.
- **Contraexemplo:** A aproximação planar anterior (`deltaLon = r / (111 * cos(lat))`) falhava perto de latitudes altas (polos), ao cruzar o antimeridiano ($\lambda \approx \pm 179.95^\circ$) e quando $c = (0, 0)$.
- **Prova da correção (Jan Matuschek):** Dado raio angular $\rho = (r / R)\cdot 1.001$:
  - Se $\varphi \pm \rho$ alcança $\pm\pi/2$ ou $\sin\rho / \cos\varphi \ge 1$, o círculo contém um polo $\implies \lambda \in [-180^\circ, 180^\circ]$.
  - Caso contrário, a tangente máxima de longitude sobre a esfera é exatamente $\Delta\lambda = \arcsin(\sin\rho / \cos\varphi)$; se $[\lambda - \Delta\lambda, \lambda + \Delta\lambda]$ cruza $\pm 180^\circ$, abre-se para $[-180^\circ, 180^\circ]$, garantindo 0 falsos negativos no filtro SQL prévio.
- **Verificação PBT:** `HistoricalBugsPropertyTests.Geolocation_BoundingBoxNuncaGeraFalsoNegativoIncluindoPolosEAntimeridiano`.

### `I-GEO-03` — Idempotência da normalização de endereços
- **Predicado:** $\forall s \in \Sigma^*:\; f(f(s)) = f(s)$, onde $f = \text{NormalizarEnderecoParaGeocodificacao}$.
- **Status:** **Contraexemplo encontrado e corrigido**.
- **Contraexemplos:** `"Av.s/n"` e `"R.,"` retornavam `"Av."` e `"R."` na 1ª chamada e `"Avenida"` e `"Rua"` na 2ª chamada (violando idempotência).
- **Correção:** Executar `SemNumeroRegex` antes de `AbreviacaoLogradouroRegex` e estender lookahead para `(?=\s|,|$)`.
- **Verificação PBT:** `HistoricalBugsPropertyTests.Nominatim_NormalizarEnderecoEhIdempotenteERemoverBairroNaoGeraVazio`.

### `I-GEO-04` — Score de recomendação limitado, monotônico e determinístico
- **Predicado:** $\text{Score}(p, d, a, \text{promo}) \in [0, 1]$, não-crescente em $p$ e $d$, não-decrescente em $a$ e $\text{promo}$, com desempate estável por `EstoqueId`.
- **Status:** **Provado**.
- **Prova:** Cada componente normalizado ($s_p, s_d, s_a, s_{\text{promo}}$) é limitado em $[0, 1]$ por `Math.Clamp` e os pesos são estritamente positivos com soma unitária ($0.35 + 0.30 + 0.20 + 0.15 = 1.00$), logo a combinação convexa pertence a $[0, 1]$ e preserva monotonicidade em cada coordenada.
- **Verificação PBT:** `HistoricalBugsPropertyTests.ScoreRecomendacao_LimitadoEmZeroUmEMonotonicoNosFatores`.

### `I-GEO-05` — Validade de coordenadas e rejeição de Null Island `(0, 0)`
- **Predicado:** $\text{CoordenadasValidas}(\varphi, \lambda) \iff (\varphi \neq 0 \lor \lambda \neq 0) \land \varphi \in [-90, 90] \land \lambda \in [-180, 180]$, e coordenadas inválidas jamais sobrescrevem coordenadas válidas salvas no cliente.
- **Status:** **Provado** (e reforçado no Web `location.ts` + `CadastroPage`/`HomePage`/`BuscaPage` + Backend `LojaService`).
- **Verificação PBT:** `historicalBugs.property.test.ts` (`location.coords`).

---

## 4. Catálogo, JSONB, Compatibilidade e UI

### `I-CAT-01` — Limites válidos de ano de motocicleta nos 3 módulos
- **Predicado:** $\forall (\text{anoInicio}, \text{anoFim}, Y_{\text{utc}}):\; 1950 \le \text{minAno} \le \text{maxAno} \le \max(1950, Y_{\text{utc}} + 2)$.
- **Status:** **Contraexemplo encontrado e corrigido** (Web e Android).
- **Contraexemplo:** Para `anoFim = 1940`, Web (`modelosMoto.ts`) e Android (`Formatters.kt`) calculavam `max = 1945 < 1950` e `min = 1950`, retornando intervalo invertido `(1950, 1945)` que impossibilitava qualquer entrada válida!
- **Correção:** Clamp inferior de `max` para `1950` em `modelosMoto.ts` e `Formatters.kt`, alinhando-os ao `GaragemService.ObterLimitesAnoPermitidos`.
- **Verificação PBT:** Validado nas 3 suítes PBT (Backend, Web e Android).

### `I-CAT-02` — Divergências cross-platform documentadas (travadas por contrato/testes)
- **Status:** **Contraexemplos legados / travados por contrato** (mantidos intencionalmente para não quebrar contratos nem testes existentes; recomendados como evolução planejada em PR dedicado):
  1. **Margem na Garagem vs. Compatibilidade (Backend):** `GaragemService` aplica `MargemAnosAnterior = 15`, enquanto `CompatibilidadeService` aplica `MargemToleranciaAnos = 5`. Uma moto cadastrada 10 anos antes do `AnoInicio` do modelo é aceita na Garagem, mas não casa automaticamente na busca por compatibilidade.
  2. **Compatibilidade `±5 anos` vs. Faixa Estrita (Web/Backend vs. Android):** Backend (`CompatibilidadeService`) e Web (`OfertaDetalhesPage.tsx`, corrigido nesta branch) aceitam tolerância de `±5 anos`; no Android, `OfertaDetalheViewModel.kt` exige `[anoInicio, anoFim]` estrito — comportamento explicitamente fixado pelo teste `MapaAndOfertaViewModelTest.ofertaRejeitaCompatibilidadeQuandoAnoForaDaFaixa` (`anoFabricacao = 2012` vs `2016..2026`).
  3. **Criação de modelo customizado na Garagem (Web vs. Android):** O Web cria modelos novos com `anoInicio = null, anoFim = null` (faixa aberta), enquanto o Android (`GaragemViewModel.kt`) envia `anoInicio = ano, anoFim = ano` (travado por `GaragemViewModelTest`), restringindo o modelo global recém-criado ao ano do primeiro usuário.

### `I-JSON-01` — Integridade JSONB de `especificacoes` e `horarios_funcionamento`
- **Predicado:**
  1. Toda saída não-nula de `NormalizarEspecificacoesJson` (Backend) e `serializeEspecificacoesJson` (Android) é parseável como JSON válido (e `JsonObject` no Android).
  2. `parseHorariosEditor(raw)` sempre retorna exatamente 7 dias sem mutar `DEFAULT_HORARIOS_LOJA`, e `parse(serialize(parse(raw))) == parse(raw)`.
- **Status:** **Contraexemplo encontrado e corrigido**.
- **Contraexemplos:**
  1. Android `serializeEspecificacoesJson("{cor: azul")` falhava no parse JSON, caía no parser de `chave: valor` e gerava `{"{cor": "azul"}` em vez de `{"detalhes": "{cor: azul"}`.
  2. Chaves legadas `seg_sab` / `seg_a_sab` só preenchiam Sábado (ignorando Seg–Sex) no Web e Android; chave `domingo` sem valor não preservava `fechado = true` em todos os formatos no Web.
- **Correção:** Fallback direto para `{"detalhes": trimmed}` quando `trimmed.startsWith("{")` é JSON inválido, e suporte completo a `seg_sab` / `seg_a_sab` em `formatters.ts` e `Formatters.kt`.
- **Verificação PBT:** Validado nas 3 suítes PBT (Backend, Web e Android).

### `I-UI-01` — Máquina de estados da busca por voz (`useVoiceSearch`)
- **Predicado:** Para qualquer sequência de eventos `(interim | final | error | manual_stop)*`, o callback `onResult` é disparado no máximo 1 vez por sessão, nunca é disparado após `error` ou `stop()` manual sem `final` prévio, e ao encerrar `isListening === false`.
- **Status:** **Contraexemplo encontrado e corrigido**.
- **Contraexemplo:** Sequência `['interim', 'manual_stop']` em `useVoiceSearch.ts` acionava o fallback de `lastTranscriptRef` dentro de `onend`, executando uma busca mesmo após o usuário cancelar explicitamente a gravação.
- **Correção:** `stop()` limpa `lastTranscriptRef.current = ''` e marca `hadErrorRef.current = true` antes de chamar `recognition.stop()`.
- **Verificação PBT:** `historicalBugs.property.test.ts` (`useVoiceSearch lifecycle state machine`).

### `I-UI-02` — Normalização de DDI `55` sem colidir com DDD `55` (WhatsApp)
- **Predicado:** Para todo telefone brasileiro local de 10 ou 11 dígitos com DDD `55` (ex.: `(55) 99999-0000`), o número enviado ao `wa.me/` deve possuir 12 ou 13 dígitos iniciados por `"5555"`.
- **Status:** **Contraexemplo encontrado e corrigido** (Web e Android).
- **Contraexemplo:** `digits.startsWith("55")` em `OfertaDetalhesPage.tsx` e `ExternalIntents.kt` tratava `(55) 99999-0000` (11 dígitos, DDD de Santa Maria/RS) como se já tivesse DDI brasileiro, abrindo link `https://wa.me/55999990000` inválido!
- **Correção:** Exigir `rawDigits.length >= 12 && rawDigits.startsWith("55")` antes de omitir o prefixo `"55"`.
- **Verificação PBT:** `HistoricalBugsPropertyTest.formatWhatsAppDigitsPreservaDdd55ESempreRetornaPrefixo55Valido`.
