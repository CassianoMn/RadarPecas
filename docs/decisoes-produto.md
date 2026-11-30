# Decisões de Produto — Demo e Fluxos do Usuário

Este registro documenta as decisões de produto tomadas para alinhar protótipo, interface e implementação ao longo das entregas P1 (`#28`) e dos refinamentos pós-P2 (`#42`, `#44`, `#45`, `#50`):

## 1. Reserva de Peças e Rotas até a Loja
- **Decisão:** Manter a arquitetura de conversão direta via **WhatsApp (`wa.me`)** para reserva com a loja física e **Google Maps** para traçado de rota externa, complementada pelo **mini-mapa Leaflet interativo** na página de detalhes da oferta (`/ofertas/:id`).
- **Justificativa:** O RadarPeças atua como plataforma de descoberta, compatibilidade e conexão (*lead generation* para lojas físicas locais), sem intermediar checkout ou logística própria nesta etapa do TCC. A métrica de conversão é contabilizada via `POST /api/ofertas/{id}/clique`.

## 2. Login Social, "Lembrar-me" e Recuperação de Senha
- **Login Social (Google/Apple):** Removidos os botões visuais simulados que exibiam `alert()`, evitando prometer fluxos OAuth inexistentes no MVP.
- **"Lembrar-me":** Implementado de forma funcional — quando marcado, o JWT é persistido em `localStorage`; quando desmarcado, fica restrito à sessão atual em `sessionStorage`.
- **"Esqueceu a senha?":** Substituído o `alert()` nativo por painel informativo inline acessível (`role="status"`), orientando sobre alteração de senha via perfil autenticado ou suporte.

## 3. Imagens do Seed e Dados Fictícios
- Links externos quebrados ou com placeholder de CDN (MercadoLivre/Motokart/Wikimedia) foram substituídos por assets otimizados locais em `public/seed/*.webp` (mantendo fallback automático no frontend).
- Removido o comportamento do painel que criava uma loja fictícia em São Paulo (`MotoPeças Expresso` / `(11) 98765-4321`) caso a consulta inicial falhasse.

## 4. Refinamentos de Navegação, Catálogo de Motos e UI (PRs #47, #48, #49 e #53)
- **Navegação unificada para "Explorar Produtos" (`#44`):** a aba/atalho de entrada da tela `/busca` foi renomeada de "Promoções" para **Explorar Produtos**, refletindo melhor o catálogo completo com filtro opcional de promoções.
- **Catálogo de motos ampliado e colaborativo (`#45`):** qualquer usuário autenticado (motociclista ou lojista) pode cadastrar novas marcas/modelos via `POST /api/modelos-moto` (reaproveitando equivalentes sem duplicar), além de margens de ano mais flexíveis na Garagem (`1950..(ano UTC + 2)`, -15/+5 anos sobre a faixa do modelo) e tolerância de ±5 anos na compatibilidade.
- **Iconografia padronizada (`#50`):** emojis e glifos Unicode soltos na interface foram substituídos por ícones consistentes da biblioteca `lucide-react`, com estados acessíveis expostos nos controles de avaliação e mapa.
