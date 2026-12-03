using System.Net;
using System.Net.Http.Headers;
using System.Net.Http.Json;
using System.Text.Json;
using RadarPecas.Application.DTOs.Auth;
using RadarPecas.Application.DTOs.Common;
using RadarPecas.Application.DTOs.Estoque;
using RadarPecas.Application.DTOs.Garagem;
using RadarPecas.Application.DTOs.Lojas;
using RadarPecas.Application.DTOs.Pecas;
using Xunit;

namespace RadarPecas.Tests;

public class ApiIntegracaoTests : IClassFixture<CustomWebApplicationFactory>
{
    private static readonly JsonSerializerOptions JsonOptions = new()
    {
        PropertyNameCaseInsensitive = true
    };

    private readonly CustomWebApplicationFactory _factory;
    private readonly HttpClient _client;

    public ApiIntegracaoTests(CustomWebApplicationFactory factory)
    {
        _factory = factory;
        _client = factory.CreateClient();
    }

    private async Task<string> ObterTokenAsync(string email, string senha)
    {
        var response = await _client.PostAsJsonAsync("/api/auth/login", new LoginRequest
        {
            Email = email,
            Senha = senha
        });
        response.EnsureSuccessStatusCode();
        var body = await response.Content.ReadFromJsonAsync<ApiResponse<LoginResponse>>(JsonOptions);
        return body!.Data!.Token;
    }

    [Fact]
    public async Task HealthCheck_E_BuscaPublica_Retornam200()
    {
        var health = await _client.GetAsync("/api/health");
        Assert.Equal(HttpStatusCode.OK, health.StatusCode);

        var busca = await _client.GetAsync("/api/busca?termo=Pastilha");
        Assert.Equal(HttpStatusCode.OK, busca.StatusCode);

        var lojas = await _client.GetAsync("/api/lojas/paginadas");
        Assert.Equal(HttpStatusCode.OK, lojas.StatusCode);
    }

    [Fact]
    public async Task Login_ComCredenciaisInvalidas_Retorna401ComMensagemUtil()
    {
        var response = await _client.PostAsJsonAsync("/api/auth/login", new LoginRequest
        {
            Email = "moto@radarpecas.test",
            Senha = "SenhaErrada99"
        });

        Assert.Equal(HttpStatusCode.Unauthorized, response.StatusCode);
        var payload = await response.Content.ReadFromJsonAsync<ApiResponse<LoginResponse>>(JsonOptions);
        Assert.NotNull(payload);
        Assert.False(payload.Success);
        Assert.Contains("Credenciais inválidas", payload.Message);
    }

    [Fact]
    public async Task ObterOfertaInexistente_Retorna404()
    {
        var response = await _client.GetAsync($"/api/ofertas/{Guid.NewGuid()}");
        Assert.Equal(HttpStatusCode.NotFound, response.StatusCode);
    }

    [Fact]
    public async Task RegisterMotociclista_ComEmailDuplicado_Retorna422()
    {
        var response = await _client.PostAsJsonAsync("/api/auth/register-motociclista", new RegisterMotociclistaRequest
        {
            Nome = "Duplicado",
            Email = "moto@radarpecas.test",
            Senha = "SenhaForte#2026"
        });

        Assert.Equal(HttpStatusCode.UnprocessableEntity, response.StatusCode);
    }

    [Fact]
    public async Task RegisterLojista_CriaUsuarioELojaAtomicamenteERetorna200()
    {
        var email = $"novolojista-{Guid.NewGuid():N}@radarpecas.test";
        var response = await _client.PostAsJsonAsync("/api/auth/register-lojista", new RegisterLojistaRequest
        {
            Nome = "Novo Lojista",
            NomeFantasia = "Nova Oficina Motos",
            EnderecoCompleto = "Av. Brasil, 500 - Itabaiana/SE",
            Latitude = -10.6850m,
            Longitude = -37.4252m,
            Email = email,
            Senha = "SenhaForte#2026"
        });

        Assert.Equal(HttpStatusCode.OK, response.StatusCode);
        var payload = await response.Content.ReadFromJsonAsync<ApiResponse<LoginResponse>>(JsonOptions);
        Assert.True(payload!.Success);
        Assert.NotNull(payload.Data);
        Assert.NotNull(payload.Data.LojaId);

        using var authClient = _factory.CreateClient();
        authClient.DefaultRequestHeaders.Authorization = new AuthenticationHeaderValue("Bearer", payload.Data.Token);
        var minhaLoja = await authClient.GetAsync("/api/lojas/minha-loja");
        Assert.Equal(HttpStatusCode.OK, minhaLoja.StatusCode);
    }

    [Fact]
    public async Task RegisterLojista_ComCnpjInvalido_Retorna422()
    {
        var email = $"cnpjinvalido-{Guid.NewGuid():N}@radarpecas.test";
        var response = await _client.PostAsJsonAsync("/api/auth/register-lojista", new RegisterLojistaRequest
        {
            Nome = "Lojista Invalido",
            NomeFantasia = "Oficina CNPJ Ruim",
            Cnpj = "11.111.111/1111-11",
            EnderecoCompleto = "Av. Brasil, 500 - Itabaiana/SE",
            Latitude = -10.6850m,
            Longitude = -37.4252m,
            Email = email,
            Senha = "SenhaForte#2026"
        });

        Assert.Equal(HttpStatusCode.UnprocessableEntity, response.StatusCode);
    }

    [Fact]
    public async Task RotasAutenticadas_SemToken_Retornam401()
    {
        var garagem = await _client.GetAsync("/api/garagem");
        Assert.Equal(HttpStatusCode.Unauthorized, garagem.StatusCode);

        var me = await _client.GetAsync("/api/auth/me");
        Assert.Equal(HttpStatusCode.Unauthorized, me.StatusCode);
    }

    [Fact]
    public async Task Motociclista_TentandoRotaDeLojista_Retorna403()
    {
        var tokenMoto = await ObterTokenAsync("moto@radarpecas.test", "Moto#2026");
        using var client = _factory.CreateClient();
        client.DefaultRequestHeaders.Authorization = new AuthenticationHeaderValue("Bearer", tokenMoto);

        var dashboard = await client.GetAsync($"/api/lojas/{_factory.LojaAId}/dashboard");
        Assert.Equal(HttpStatusCode.Forbidden, dashboard.StatusCode);

        var postEstoque = await client.PostAsJsonAsync("/api/estoque", new CreateEstoqueRequest
        {
            LojaId = _factory.LojaAId,
            PecaId = _factory.PecaId,
            QuantidadeEstoque = 5,
            PrecoVenda = 50m
        });
        Assert.Equal(HttpStatusCode.Forbidden, postEstoque.StatusCode);
    }

    [Fact]
    public async Task LojistaA_NaoPodeAcessarOuAlterarRecursosDoLojistaB_IDOR_Retorna403()
    {
        var tokenA = await ObterTokenAsync("lojaa@radarpecas.test", "Loja#2026");
        using var client = _factory.CreateClient();
        client.DefaultRequestHeaders.Authorization = new AuthenticationHeaderValue("Bearer", tokenA);

        var dashboardOwn = await client.GetAsync($"/api/lojas/{_factory.LojaAId}/dashboard");
        Assert.Equal(HttpStatusCode.OK, dashboardOwn.StatusCode);

        var dashboardB = await client.GetAsync($"/api/lojas/{_factory.LojaBId}/dashboard");
        Assert.Equal(HttpStatusCode.Forbidden, dashboardB.StatusCode);

        var putLojaB = await client.PutAsJsonAsync($"/api/lojas/{_factory.LojaBId}", new UpdateLojaRequest
        {
            NomeFantasia = "Tentativa IDOR",
            EnderecoCompleto = "Av. Central, 100 - Itabaiana/SE"
        });
        Assert.Equal(HttpStatusCode.Forbidden, putLojaB.StatusCode);

        var putEstoqueB = await client.PutAsJsonAsync($"/api/estoque/{_factory.EstoqueLojaBId}", new UpdateEstoqueRequest
        {
            QuantidadeEstoque = 99,
            PrecoVenda = 10m
        });
        Assert.Equal(HttpStatusCode.Forbidden, putEstoqueB.StatusCode);

        var delEstoqueB = await client.DeleteAsync($"/api/estoque/{_factory.EstoqueLojaBId}");
        Assert.Equal(HttpStatusCode.Forbidden, delEstoqueB.StatusCode);
    }

    [Fact]
    public async Task RegistrarVisualizacaoEClique_EmOfertaValida_Retorna200()
    {
        var vis = await _client.PostAsync($"/api/ofertas/{_factory.EstoqueLojaAId}/visualizacao", null);
        Assert.Equal(HttpStatusCode.OK, vis.StatusCode);

        var clique = await _client.PostAsync($"/api/ofertas/{_factory.EstoqueLojaAId}/clique", null);
        Assert.Equal(HttpStatusCode.OK, clique.StatusCode);
    }

    [Fact]
    public async Task Motociclista_PodeCadastrarNovoModelo_SemDuplicarExistente()
    {
        var tokenMoto = await ObterTokenAsync("moto@radarpecas.test", "Moto#2026");
        using var client = _factory.CreateClient();
        client.DefaultRequestHeaders.Authorization = new AuthenticationHeaderValue("Bearer", tokenMoto);

        var primeiroCadastro = await client.PostAsJsonAsync("/api/modelos-moto", new CreateModeloMotoRequest
        {
            Marca = "Royal Enfield",
            Modelo = "Hunter 350",
            AnoInicio = 2023,
            AnoFim = null
        });
        Assert.Equal(HttpStatusCode.Created, primeiroCadastro.StatusCode);
        var primeiroPayload = await primeiroCadastro.Content.ReadFromJsonAsync<ApiResponse<ModeloMotoResponse>>(JsonOptions);
        Assert.NotNull(primeiroPayload?.Data);
        Assert.Equal("Royal Enfield", primeiroPayload!.Data!.Marca);

        var segundoCadastro = await client.PostAsJsonAsync("/api/modelos-moto", new CreateModeloMotoRequest
        {
            Marca = " royal enfield ",
            Modelo = " hunter 350 "
        });
        Assert.Equal(HttpStatusCode.Created, segundoCadastro.StatusCode);
        var segundoPayload = await segundoCadastro.Content.ReadFromJsonAsync<ApiResponse<ModeloMotoResponse>>(JsonOptions);
        Assert.Equal(primeiroPayload.Data.Id, segundoPayload!.Data!.Id);

        var outroModelo = await client.PostAsJsonAsync("/api/modelos-moto", new CreateModeloMotoRequest
        {
            Marca = "royal enfield",
            Modelo = "Meteor 350"
        });
        Assert.Equal(HttpStatusCode.Created, outroModelo.StatusCode);
        var outroPayload = await outroModelo.Content.ReadFromJsonAsync<ApiResponse<ModeloMotoResponse>>(JsonOptions);
        Assert.Equal("Royal Enfield", outroPayload?.Data?.Marca);
    }

    [Fact]
    public async Task Garagem_AceitaMargemAmpliadaDeAnos_ERejeitaAnosForaDaFaixaGlobal()
    {
        var tokenMoto = await ObterTokenAsync("moto@radarpecas.test", "Moto#2026");
        using var client = _factory.CreateClient();
        client.DefaultRequestHeaders.Authorization = new AuthenticationHeaderValue("Bearer", tokenMoto);

        // Modelo seeded tem AnoInicio = 2016 e AnoFim = 2026; margem aceita 2010 (>= 2001)
        var resMargemAnterior = await client.PostAsJsonAsync("/api/garagem", new AddGaragemMotoRequest
        {
            ModeloMotoId = _factory.ModeloMotoId,
            AnoFabricacao = 2010,
            Apelido = "CG Margem"
        });
        Assert.Equal(HttpStatusCode.Created, resMargemAnterior.StatusCode);

        // Modelo sem AnoFim aceita até AnoAtual + 2
        var modeloAbertoRes = await client.PostAsJsonAsync("/api/modelos-moto", new CreateModeloMotoRequest
        {
            Marca = "Bajaj",
            Modelo = "Dominar 400"
        });
        modeloAbertoRes.EnsureSuccessStatusCode();
        var modeloAberto = await modeloAbertoRes.Content.ReadFromJsonAsync<ApiResponse<ModeloMotoResponse>>(JsonOptions);

        var anoFuturoPermitido = DateTime.UtcNow.Year + 2;
        var resAnoFuturo = await client.PostAsJsonAsync("/api/garagem", new AddGaragemMotoRequest
        {
            ModeloMotoId = modeloAberto!.Data!.Id,
            AnoFabricacao = anoFuturoPermitido
        });
        Assert.Equal(HttpStatusCode.Created, resAnoFuturo.StatusCode);

        var resInvalido = await client.PostAsJsonAsync("/api/garagem", new AddGaragemMotoRequest
        {
            ModeloMotoId = modeloAberto.Data.Id,
            AnoFabricacao = DateTime.UtcNow.Year + 5
        });
        Assert.Equal(HttpStatusCode.UnprocessableEntity, resInvalido.StatusCode);
    }

    [Fact]
    public async Task RefreshToken_RenovaSessao_ENaoPodeSerUsadoComoAccessToken()
    {
        var loginRes = await _client.PostAsJsonAsync("/api/auth/login", new LoginRequest
        {
            Email = "moto@radarpecas.test",
            Senha = "Moto#2026"
        });
        loginRes.EnsureSuccessStatusCode();
        var loginPayload = await loginRes.Content.ReadFromJsonAsync<ApiResponse<LoginResponse>>(JsonOptions);
        Assert.NotNull(loginPayload?.Data?.RefreshToken);

        // Refresh token NÃO pode ser aceito como Bearer em rota protegida
        using var refreshAsBearerClient = _factory.CreateClient();
        refreshAsBearerClient.DefaultRequestHeaders.Authorization =
            new AuthenticationHeaderValue("Bearer", loginPayload!.Data!.RefreshToken);
        var meComRefresh = await refreshAsBearerClient.GetAsync("/api/auth/me");
        Assert.Equal(HttpStatusCode.Unauthorized, meComRefresh.StatusCode);

        // Refresh válido gera novo par de tokens
        var refreshRes = await _client.PostAsJsonAsync("/api/auth/refresh", new RefreshTokenRequest
        {
            RefreshToken = loginPayload.Data.RefreshToken!
        });
        Assert.Equal(HttpStatusCode.OK, refreshRes.StatusCode);
        var refreshPayload = await refreshRes.Content.ReadFromJsonAsync<ApiResponse<LoginResponse>>(JsonOptions);
        Assert.True(refreshPayload!.Success);
        Assert.False(string.IsNullOrWhiteSpace(refreshPayload.Data?.Token));
        Assert.False(string.IsNullOrWhiteSpace(refreshPayload.Data?.RefreshToken));

        // Novo access token funciona normalmente em /api/auth/me
        using var renewedClient = _factory.CreateClient();
        renewedClient.DefaultRequestHeaders.Authorization =
            new AuthenticationHeaderValue("Bearer", refreshPayload.Data!.Token);
        var meRenovado = await renewedClient.GetAsync("/api/auth/me");
        Assert.Equal(HttpStatusCode.OK, meRenovado.StatusCode);

        // Refresh inválido retorna 401
        var refreshInvalido = await _client.PostAsJsonAsync("/api/auth/refresh", new RefreshTokenRequest
        {
            RefreshToken = "invalido"
        });
        Assert.Equal(HttpStatusCode.Unauthorized, refreshInvalido.StatusCode);
    }

    [Fact]
    public async Task SeedAssets_SaoServidosPelaApiParaClientesMobile()
    {
        var response = await _client.GetAsync("/seed/pastilha-freio.webp");
        Assert.Equal(HttpStatusCode.OK, response.StatusCode);
        Assert.Equal("image/webp", response.Content.Headers.ContentType?.MediaType);
    }

    [Fact]
    public async Task PatchFotoPeca_LojistaAtualizaERemoveFoto_MotociclistaRecebe403_UrlInvalidaRecebe422()
    {
        var unauth = await _client.PatchAsJsonAsync($"/api/pecas/{_factory.PecaId}/foto", new UpdatePecaFotoRequest
        {
            FotoPecaUrl = "/seed/pastilha-freio.webp"
        });
        Assert.Equal(HttpStatusCode.Unauthorized, unauth.StatusCode);

        var tokenMoto = await ObterTokenAsync("moto@radarpecas.test", "Moto#2026");
        using var motoClient = _factory.CreateClient();
        motoClient.DefaultRequestHeaders.Authorization = new AuthenticationHeaderValue("Bearer", tokenMoto);

        var forbidden = await motoClient.PatchAsJsonAsync($"/api/pecas/{_factory.PecaId}/foto", new UpdatePecaFotoRequest
        {
            FotoPecaUrl = "/seed/pastilha-freio.webp"
        });
        Assert.Equal(HttpStatusCode.Forbidden, forbidden.StatusCode);

        var tokenLojista = await ObterTokenAsync("lojaa@radarpecas.test", "Loja#2026");
        using var lojistaClient = _factory.CreateClient();
        lojistaClient.DefaultRequestHeaders.Authorization = new AuthenticationHeaderValue("Bearer", tokenLojista);

        var invalid = await lojistaClient.PatchAsJsonAsync($"/api/pecas/{_factory.PecaId}/foto", new UpdatePecaFotoRequest
        {
            FotoPecaUrl = "data:image/svg+xml;base64,PHN2Zz4="
        });
        Assert.Equal(HttpStatusCode.UnprocessableEntity, invalid.StatusCode);

        var notFound = await lojistaClient.PatchAsJsonAsync("/api/pecas/99999/foto", new UpdatePecaFotoRequest
        {
            FotoPecaUrl = "/seed/pastilha-freio.webp"
        });
        Assert.Equal(HttpStatusCode.NotFound, notFound.StatusCode);

        var okUpdate = await lojistaClient.PatchAsJsonAsync($"/api/pecas/{_factory.PecaId}/foto", new UpdatePecaFotoRequest
        {
            FotoPecaUrl = "/seed/pastilha-freio.webp"
        });
        Assert.Equal(HttpStatusCode.OK, okUpdate.StatusCode);

        var ofertaRes = await _client.GetAsync($"/api/ofertas/{_factory.EstoqueLojaAId}");
        ofertaRes.EnsureSuccessStatusCode();
        var ofertaPayload = await ofertaRes.Content.ReadFromJsonAsync<ApiResponse<OfertaDetalheResponse>>(JsonOptions);
        Assert.Equal("/seed/pastilha-freio.webp", ofertaPayload!.Data!.Peca.FotoPecaUrl);

        var okClear = await lojistaClient.PatchAsJsonAsync($"/api/pecas/{_factory.PecaId}/foto", new UpdatePecaFotoRequest
        {
            FotoPecaUrl = null
        });
        Assert.Equal(HttpStatusCode.OK, okClear.StatusCode);
        var clearPayload = await okClear.Content.ReadFromJsonAsync<ApiResponse<PecaResponse>>(JsonOptions);
        Assert.Null(clearPayload!.Data!.FotoPecaUrl);
    }

    [Fact]
    public async Task GetCategorias_ComModeloMotoId_RetornaApenasCategoriasCompativeis()
    {
        var resCompat = await _client.GetAsync($"/api/pecas/categorias?modeloMotoId={_factory.ModeloMotoId}&anoFabricacao=2022");
        Assert.Equal(HttpStatusCode.OK, resCompat.StatusCode);
        var payloadCompat = await resCompat.Content.ReadFromJsonAsync<ApiResponse<List<string>>>(JsonOptions);
        Assert.True(payloadCompat!.Success);
        Assert.Equal(new[] { "Freios" }, payloadCompat.Data);

        var resVazio = await _client.GetAsync("/api/pecas/categorias?modeloMotoId=99999");
        Assert.Equal(HttpStatusCode.OK, resVazio.StatusCode);
        var payloadVazio = await resVazio.Content.ReadFromJsonAsync<ApiResponse<List<string>>>(JsonOptions);
        Assert.True(payloadVazio!.Success);
        Assert.Empty(payloadVazio.Data!);
    }

    [Fact]
    public async Task DeleteProfile_ExcluiContaEInvalidaTokenAnteriorERefreshToken()
    {
        var email = $"exclusao-{Guid.NewGuid():N}@radarpecas.test";
        var registerRes = await _client.PostAsJsonAsync("/api/auth/register-lojista", new RegisterLojistaRequest
        {
            Nome = "Lojista Exclusão",
            NomeFantasia = "Oficina Temporária",
            EnderecoCompleto = "Av. Ivo de Carvalho, 150 - Itabaiana/SE",
            Latitude = -10.6850m,
            Longitude = -37.4252m,
            Email = email,
            Senha = "SenhaForte#2026"
        });
        registerRes.EnsureSuccessStatusCode();
        var authPayload = await registerRes.Content.ReadFromJsonAsync<ApiResponse<LoginResponse>>(JsonOptions);
        var token = authPayload!.Data!.Token;
        var refreshToken = authPayload.Data.RefreshToken!;
        var lojaId = authPayload.Data.LojaId!.Value;

        using var authClient = _factory.CreateClient();
        authClient.DefaultRequestHeaders.Authorization = new AuthenticationHeaderValue("Bearer", token);

        var addMotoRes = await authClient.PostAsJsonAsync("/api/garagem", new AddGaragemMotoRequest
        {
            ModeloMotoId = _factory.ModeloMotoId,
            AnoFabricacao = 2022,
            Apelido = "Moto Exclusão"
        });
        Assert.Equal(HttpStatusCode.Created, addMotoRes.StatusCode);

        var addEstoqueRes = await authClient.PostAsJsonAsync("/api/estoque", new CreateEstoqueRequest
        {
            LojaId = lojaId,
            PecaId = _factory.PecaId,
            QuantidadeEstoque = 3,
            PrecoVenda = 75m
        });
        Assert.Equal(HttpStatusCode.Created, addEstoqueRes.StatusCode);
        var estoquePayload = await addEstoqueRes.Content.ReadFromJsonAsync<ApiResponse<EstoqueItemResponse>>(JsonOptions);
        var ofertaId = estoquePayload!.Data!.Id;

        var unauthDelete = await _client.SendAsync(new HttpRequestMessage(HttpMethod.Delete, "/api/auth/profile")
        {
            Content = JsonContent.Create(new DeleteAccountRequest { SenhaAtual = "SenhaForte#2026" })
        });
        Assert.Equal(HttpStatusCode.Unauthorized, unauthDelete.StatusCode);

        var senhaErradaDelete = await authClient.SendAsync(new HttpRequestMessage(HttpMethod.Delete, "/api/auth/profile")
        {
            Content = JsonContent.Create(new DeleteAccountRequest { SenhaAtual = "SenhaErrada#99" })
        });
        Assert.Equal(HttpStatusCode.UnprocessableEntity, senhaErradaDelete.StatusCode);

        var okDelete = await authClient.SendAsync(new HttpRequestMessage(HttpMethod.Delete, "/api/auth/profile")
        {
            Content = JsonContent.Create(new DeleteAccountRequest { SenhaAtual = "SenhaForte#2026" })
        });
        Assert.Equal(HttpStatusCode.OK, okDelete.StatusCode);

        // Token anterior e refresh token são rejeitados imediatamente após exclusão
        var meAposExclusao = await authClient.GetAsync("/api/auth/me");
        Assert.Equal(HttpStatusCode.Unauthorized, meAposExclusao.StatusCode);

        var refreshAposExclusao = await _client.PostAsJsonAsync("/api/auth/refresh", new RefreshTokenRequest
        {
            RefreshToken = refreshToken
        });
        Assert.Equal(HttpStatusCode.Unauthorized, refreshAposExclusao.StatusCode);

        var loginAposExclusao = await _client.PostAsJsonAsync("/api/auth/login", new LoginRequest
        {
            Email = email,
            Senha = "SenhaForte#2026"
        });
        Assert.Equal(HttpStatusCode.Unauthorized, loginAposExclusao.StatusCode);

        var lojaAposExclusao = await _client.GetAsync($"/api/lojas/{lojaId}");
        Assert.Equal(HttpStatusCode.NotFound, lojaAposExclusao.StatusCode);

        var ofertaAposExclusao = await _client.GetAsync($"/api/ofertas/{ofertaId}");
        Assert.Equal(HttpStatusCode.NotFound, ofertaAposExclusao.StatusCode);
    }

    [Fact]
    public async Task DesativarReativarEExcluirLoja_RespeitaAntiIdorEVisibilidadePublica()
    {
        // Motociclista recebe 403 nas rotas de gestão de loja
        var tokenMoto = await ObterTokenAsync("moto@radarpecas.test", "Moto#2026");
        using var motoClient = _factory.CreateClient();
        motoClient.DefaultRequestHeaders.Authorization = new AuthenticationHeaderValue("Bearer", tokenMoto);

        var motoDesativar = await motoClient.PatchAsync($"/api/lojas/{_factory.LojaAId}/desativar", null);
        Assert.Equal(HttpStatusCode.Forbidden, motoDesativar.StatusCode);

        // Lojista A não pode desativar, reativar ou excluir Loja B (anti-IDOR)
        var tokenA = await ObterTokenAsync("lojaa@radarpecas.test", "Loja#2026");
        using var lojistaAClient = _factory.CreateClient();
        lojistaAClient.DefaultRequestHeaders.Authorization = new AuthenticationHeaderValue("Bearer", tokenA);

        Assert.Equal(HttpStatusCode.Forbidden, (await lojistaAClient.PatchAsync($"/api/lojas/{_factory.LojaBId}/desativar", null)).StatusCode);
        Assert.Equal(HttpStatusCode.Forbidden, (await lojistaAClient.PatchAsync($"/api/lojas/{_factory.LojaBId}/reativar", null)).StatusCode);
        Assert.Equal(HttpStatusCode.Forbidden, (await lojistaAClient.DeleteAsync($"/api/lojas/{_factory.LojaBId}")).StatusCode);

        // Cria um lojista isolado para exercitar desativação, reativação e exclusão
        var email = $"gestao-loja-{Guid.NewGuid():N}@radarpecas.test";
        var regRes = await _client.PostAsJsonAsync("/api/auth/register-lojista", new RegisterLojistaRequest
        {
            Nome = "Lojista Ciclo",
            NomeFantasia = "Oficina Ciclo Único",
            EnderecoCompleto = "Rua Percílio Andrade, 200 - Itabaiana/SE",
            Latitude = -10.6845m,
            Longitude = -37.4250m,
            Email = email,
            Senha = "SenhaForte#2026"
        });
        regRes.EnsureSuccessStatusCode();
        var regPayload = await regRes.Content.ReadFromJsonAsync<ApiResponse<LoginResponse>>(JsonOptions);
        var lojaId = regPayload!.Data!.LojaId!.Value;

        using var ownerClient = _factory.CreateClient();
        ownerClient.DefaultRequestHeaders.Authorization = new AuthenticationHeaderValue("Bearer", regPayload.Data.Token);

        var addEstoque = await ownerClient.PostAsJsonAsync("/api/estoque", new CreateEstoqueRequest
        {
            LojaId = lojaId,
            PecaId = _factory.PecaId,
            QuantidadeEstoque = 7,
            PrecoVenda = 89.90m
        });
        addEstoque.EnsureSuccessStatusCode();
        var ofertaId = (await addEstoque.Content.ReadFromJsonAsync<ApiResponse<EstoqueItemResponse>>(JsonOptions))!.Data!.Id;

        var desativarRes = await ownerClient.PatchAsync($"/api/lojas/{lojaId}/desativar", null);
        Assert.Equal(HttpStatusCode.OK, desativarRes.StatusCode);
        var desativarPayload = await desativarRes.Content.ReadFromJsonAsync<ApiResponse<LojaResponse>>(JsonOptions);
        Assert.False(desativarPayload!.Data!.Ativa);

        // Oculta nas rotas públicas, mas acessível ao proprietário via /minha-loja e /estoque
        var listaPublica = await _client.GetFromJsonAsync<ApiResponse<List<LojaResponse>>>("/api/lojas", JsonOptions);
        Assert.DoesNotContain(listaPublica!.Data!, l => l.Id == lojaId);
        Assert.Equal(HttpStatusCode.NotFound, (await _client.GetAsync($"/api/lojas/{lojaId}")).StatusCode);
        Assert.Equal(HttpStatusCode.NotFound, (await _client.GetAsync($"/api/ofertas/{ofertaId}")).StatusCode);
        Assert.Equal(HttpStatusCode.NotFound, (await _client.GetAsync($"/api/lojas/{lojaId}/estoque")).StatusCode);
        Assert.Equal(HttpStatusCode.NotFound, (await _client.GetAsync($"/api/lojas/{lojaId}/avaliacoes")).StatusCode);
        Assert.Equal(HttpStatusCode.NotFound, (await lojistaAClient.GetAsync($"/api/lojas/{lojaId}/estoque")).StatusCode);
        Assert.Equal(HttpStatusCode.NotFound, (await lojistaAClient.GetAsync($"/api/lojas/{lojaId}/avaliacoes")).StatusCode);

        // Métricas públicas não devem ser incrementadas para ofertas de loja desativada
        await _client.PostAsync($"/api/ofertas/{ofertaId}/visualizacao", null);
        await _client.PostAsync($"/api/ofertas/{ofertaId}/clique", null);
        var dashInativa = await ownerClient.GetFromJsonAsync<ApiResponse<DashboardLojistaResponse>>($"/api/lojas/{lojaId}/dashboard", JsonOptions);
        Assert.Equal(0, dashInativa!.Data!.TotalVisualizacoesOfertas);
        Assert.Equal(0, dashInativa.Data.TotalCliquesOfertas);

        var avaliarInativa = await motoClient.PostAsJsonAsync($"/api/lojas/{lojaId}/avaliacoes", new RadarPecas.Application.DTOs.Avaliacoes.CriarAvaliacaoRequest
        {
            Nota = 5,
            Recomenda = true
        });
        Assert.Equal(HttpStatusCode.NotFound, avaliarInativa.StatusCode);

        // Proprietário continua acessando sua loja pausada, estoque, avaliações e vínculo em /auth/me
        Assert.Equal(HttpStatusCode.OK, (await ownerClient.GetAsync($"/api/lojas/{lojaId}/estoque")).StatusCode);
        Assert.Equal(HttpStatusCode.OK, (await ownerClient.GetAsync($"/api/lojas/{lojaId}/avaliacoes")).StatusCode);

        var meInativa = await ownerClient.GetFromJsonAsync<ApiResponse<UserProfileResponse>>("/api/auth/me", JsonOptions);
        Assert.Equal(lojaId, meInativa!.Data!.LojaId);
        Assert.Equal("Oficina Ciclo Único", meInativa.Data.NomeLoja);

        var minhaLojaInativa = await ownerClient.GetAsync("/api/lojas/minha-loja");
        Assert.Equal(HttpStatusCode.OK, minhaLojaInativa.StatusCode);
        var minhaLojaPayload = await minhaLojaInativa.Content.ReadFromJsonAsync<ApiResponse<LojaResponse>>(JsonOptions);
        Assert.False(minhaLojaPayload!.Data!.Ativa);

        var reativarRes = await ownerClient.PatchAsync($"/api/lojas/{lojaId}/reativar", null);
        Assert.Equal(HttpStatusCode.OK, reativarRes.StatusCode);
        Assert.Equal(HttpStatusCode.OK, (await _client.GetAsync($"/api/lojas/{lojaId}")).StatusCode);
        Assert.Equal(HttpStatusCode.OK, (await _client.GetAsync($"/api/ofertas/{ofertaId}")).StatusCode);

        var excluirRes = await ownerClient.DeleteAsync($"/api/lojas/{lojaId}");
        Assert.Equal(HttpStatusCode.OK, excluirRes.StatusCode);
        Assert.Equal(HttpStatusCode.NotFound, (await ownerClient.GetAsync("/api/lojas/minha-loja")).StatusCode);
        Assert.Equal(HttpStatusCode.NotFound, (await _client.GetAsync($"/api/lojas/{lojaId}")).StatusCode);
    }
}
