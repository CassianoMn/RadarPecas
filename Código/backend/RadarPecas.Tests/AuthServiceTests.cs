using System.IdentityModel.Tokens.Jwt;
using System.Security.Claims;
using System.Text;
using Microsoft.EntityFrameworkCore;
using Microsoft.Extensions.Configuration;
using Microsoft.IdentityModel.Tokens;
using Moq;
using RadarPecas.Application.DTOs.Auth;
using RadarPecas.Application.Interfaces;
using RadarPecas.Application.Services;
using RadarPecas.Domain.Entities;
using RadarPecas.Domain.Enums;
using RadarPecas.Infrastructure.Data;
using RadarPecas.Infrastructure.Services;
using Xunit;

namespace RadarPecas.Tests;

public class AuthServiceTests
{
    private const string EmailOriginal = "moto@example.test";
    private const string NomeOriginal = "Cliente de teste";
    private const string HashOriginal = "hash-atual";
    private const string SenhaOriginal = "SenhaAtual123";
    private readonly PasswordHasherService _hasher = new();
    private readonly Mock<IPasswordHasherService> _senhas = new(MockBehavior.Strict);
    private readonly Mock<IJwtTokenService> _tokens = new(MockBehavior.Strict);

    [Fact]
    public void PasswordHasher_DeveGerarHashValidoEVerificarCorretamente()
    {
        var senha = "SenhaSegura@2026!";
        var hash = _hasher.HashPassword(senha);

        Assert.NotNull(hash);
        Assert.StartsWith("$2", hash); // Padrão BCrypt
        Assert.True(_hasher.VerifyPassword(senha, hash));
        Assert.False(_hasher.VerifyPassword("SenhaErrada", hash));
    }

    [Theory]
    [InlineData(TipoUsuario.MOTOCICLISTA)]
    [InlineData(TipoUsuario.LOJISTA)]
    public void JwtTokenService_DeveGerarTokenAssinadoComClaimsEPrazoCorretos(TipoUsuario tipo)
    {
        const string segredoDeTeste = "chave-reservada-aos-testes-de-token-nao-usar-em-producao";
        const string issuer = "RadarPecasAPI-Teste";
        const string audience = "RadarPecasApp-Teste";
        const int horasDeValidade = 6;
        var inMemorySettings = new Dictionary<string, string?>
        {
            ["Jwt:Secret"] = segredoDeTeste,
            ["Jwt:Issuer"] = issuer,
            ["Jwt:Audience"] = audience,
            ["Jwt:ExpirationHours"] = horasDeValidade.ToString()
        };

        IConfiguration configuration = new ConfigurationBuilder()
            .AddInMemoryCollection(inMemorySettings)
            .Build();

        var jwtService = new JwtTokenService(configuration);

        var usuario = CriarUsuario();
        usuario.TipoUsuario = tipo;
        var loja = tipo == TipoUsuario.LOJISTA ? new Loja { NomeFantasia = "Oficina de teste" } : null;

        var antesDaEmissao = DateTime.UtcNow;
        var token = jwtService.GenerateToken(usuario, loja);
        var depoisDaEmissao = DateTime.UtcNow;
        var principal = new JwtSecurityTokenHandler().ValidateToken(token, new TokenValidationParameters
        {
            IssuerSigningKey = new SymmetricSecurityKey(Encoding.UTF8.GetBytes(segredoDeTeste)),
            ValidateIssuerSigningKey = true,
            ValidAlgorithms = [SecurityAlgorithms.HmacSha256],
            ValidIssuer = issuer,
            ValidAudience = audience,
            ValidateLifetime = true,
            ClockSkew = TimeSpan.Zero
        }, out var tokenValidado);

        var jwt = Assert.IsType<JwtSecurityToken>(tokenValidado);
        Assert.Equal(issuer, jwt.Issuer);
        Assert.Equal(audience, Assert.Single(jwt.Audiences));
        Assert.InRange(jwt.ValidTo,
            antesDaEmissao.AddHours(horasDeValidade).AddSeconds(-1),
            depoisDaEmissao.AddHours(horasDeValidade));
        Assert.Equal(usuario.Id.ToString(), principal.FindFirst(ClaimTypes.NameIdentifier)?.Value);
        Assert.Equal(usuario.Nome, principal.FindFirst(ClaimTypes.Name)?.Value);
        Assert.Equal(usuario.Email, principal.FindFirst(ClaimTypes.Email)?.Value);
        Assert.True(principal.IsInRole(tipo.ToString()));
        Assert.Equal(tipo.ToString(), principal.FindFirst("tipo_usuario")?.Value);
        Assert.Equal(loja?.Id.ToString(), principal.FindFirst("loja_id")?.Value);
        Assert.Equal(loja?.NomeFantasia, principal.FindFirst("nome_loja")?.Value);
    }

    [Fact]
    public void JwtTokenService_RefreshTokenDeveValidarApenasTokensDeRefresh()
    {
        var inMemorySettings = new Dictionary<string, string?>
        {
            {"Jwt:Secret", "chave_secreta_super_segura_para_testes_unitarios_123456789!"},
            {"Jwt:Issuer", "RadarPecasAPI"},
            {"Jwt:Audience", "RadarPecasApp"},
            {"Jwt:ExpirationHours", "24"},
            {"Jwt:RefreshExpirationDays", "30"}
        };

        IConfiguration configuration = new ConfigurationBuilder()
            .AddInMemoryCollection(inMemorySettings)
            .Build();

        var jwtService = new JwtTokenService(configuration);
        var usuario = new Usuario
        {
            Id = Guid.NewGuid(),
            Nome = "Motociclista Refresh",
            Email = "refresh@radarpecas.com.br",
            TipoUsuario = TipoUsuario.MOTOCICLISTA
        };

        var accessToken = jwtService.GenerateToken(usuario);
        var refreshToken = jwtService.GenerateRefreshToken(usuario);

        Assert.Equal(usuario.Id, jwtService.ValidateRefreshToken(refreshToken));
        Assert.Null(jwtService.ValidateRefreshToken(accessToken));
        Assert.Null(jwtService.ValidateRefreshToken("token.invalido.aqui"));
    }

    [Fact]
    public void UpdateProfileRequest_DevePermitirCamposDeNomeEmailESenha()
    {
        var request = new UpdateProfileRequest
        {
            Nome = "Novo Nome",
            Email = "novonome@email.com",
            SenhaAtual = "SenhaAntiga123",
            NovaSenha = "NovaSenhaSegura123"
        };

        Assert.Equal("Novo Nome", request.Nome);
        Assert.Equal("novonome@email.com", request.Email);
        Assert.Equal("SenhaAntiga123", request.SenhaAtual);
        Assert.Equal("NovaSenhaSegura123", request.NovaSenha);
    }

    [Fact]
    public async Task LoginAsync_AutenticaEmailNormalizadoESelecionaLojaAtiva()
    {
        await using var banco = BancoEmMemoria.Criar();
        var usuario = CriarUsuario();
        usuario.TipoUsuario = TipoUsuario.LOJISTA;
        var lojaAtiva = new Loja { UsuarioId = usuario.Id, NomeFantasia = "Oficina aberta" };
        banco.AddRange(usuario, new Loja { UsuarioId = usuario.Id, Ativa = false }, lojaAtiva);
        await banco.SaveChangesAsync();
        _senhas.Setup(s => s.VerifyPassword(SenhaOriginal, HashOriginal)).Returns(true);
        ConfigurarEmissaoDeTokens(usuario, lojaAtiva, "token-lojista", "refresh-lojista");

        var resultado = await CriarServico(banco).LoginAsync(new LoginRequest
        {
            Email = "  MOTO@EXAMPLE.TEST  ",
            Senha = SenhaOriginal
        });

        Assert.True(resultado.Success, resultado.Message);
        var login = Assert.IsType<LoginResponse>(resultado.Data);
        Assert.Equal("token-lojista", login.Token);
        Assert.Equal("refresh-lojista", login.RefreshToken);
        Assert.NotNull(login.ExpiresAtUtc);
        Assert.NotNull(login.RefreshExpiresAtUtc);
        Assert.Equal(usuario.Id, login.UserId);
        Assert.Equal("LOJISTA", login.TipoUsuario);
        Assert.Equal(lojaAtiva.Id, login.LojaId);
        Assert.Equal(lojaAtiva.NomeFantasia, login.NomeLoja);
    }

    [Theory]
    [InlineData(EmailOriginal)]
    [InlineData("desconhecido@example.test")]
    public async Task LoginAsync_RecusaCredenciaisSemIdentificarSeEmailExiste(string email)
    {
        await using var banco = BancoEmMemoria.Criar();
        banco.Usuarios.Add(CriarUsuario());
        await banco.SaveChangesAsync();
        _senhas.Setup(s => s.VerifyPassword("SenhaIncorreta123", HashOriginal)).Returns(false);

        var resultado = await CriarServico(banco).LoginAsync(new LoginRequest
        {
            Email = email,
            Senha = "SenhaIncorreta123"
        });

        Assert.False(resultado.Success);
        Assert.Null(resultado.Data);
        Assert.Equal("Credenciais inválidas. Verifique seu e-mail e senha.", resultado.Message);
    }

    [Fact]
    public async Task RegisterMotociclistaAsync_GravaEmailNormalizadoEHash()
    {
        const string senha = "SenhaNova123";
        await using var banco = BancoEmMemoria.Criar();
        _senhas.Setup(s => s.HashPassword(senha)).Returns("hash-novo");
        _tokens.Setup(s => s.GenerateToken(It.Is<Usuario>(u => u.TipoUsuario == TipoUsuario.MOTOCICLISTA), null))
            .Returns("token-motociclista");
        _tokens.Setup(s => s.GenerateRefreshToken(It.Is<Usuario>(u => u.TipoUsuario == TipoUsuario.MOTOCICLISTA)))
            .Returns("refresh-motociclista");
        _tokens.Setup(s => s.GetAccessTokenExpirationUtc()).Returns(DateTime.UtcNow.AddHours(24));
        _tokens.Setup(s => s.GetRefreshTokenExpirationUtc()).Returns(DateTime.UtcNow.AddDays(30));

        var resultado = await CriarServico(banco).RegisterMotociclistaAsync(new RegisterMotociclistaRequest
        {
            Nome = "  Nova Motociclista  ",
            Email = "  MOTO.NOVA@EXAMPLE.TEST  ",
            Senha = senha
        });

        Assert.True(resultado.Success, resultado.Message);
        var usuario = await banco.Usuarios.AsNoTracking().SingleAsync();
        Assert.Equal("Nova Motociclista", usuario.Nome);
        Assert.Equal("moto.nova@example.test", usuario.Email);
        Assert.Equal("hash-novo", usuario.SenhaHash);
        Assert.Equal(TipoUsuario.MOTOCICLISTA, usuario.TipoUsuario);
        var login = Assert.IsType<LoginResponse>(resultado.Data);
        Assert.Equal(usuario.Id, login.UserId);
        Assert.Equal("token-motociclista", login.Token);
        Assert.Equal("refresh-motociclista", login.RefreshToken);
    }

    [Fact]
    public async Task RegisterMotociclistaAsync_RecusaContaComEmailJaCadastrado()
    {
        await using var banco = BancoEmMemoria.Criar();
        banco.Usuarios.Add(CriarUsuario());
        await banco.SaveChangesAsync();

        var resultado = await CriarServico(banco).RegisterMotociclistaAsync(new RegisterMotociclistaRequest
        {
            Nome = "Outro nome",
            Email = "  MOTO@EXAMPLE.TEST  ",
            Senha = "SenhaNova123"
        });

        Assert.False(resultado.Success);
        Assert.Contains("já está cadastrado", resultado.Message);
        Assert.Equal(1, await banco.Usuarios.CountAsync());
    }

    [Theory]
    [InlineData("novo@example.test", "SenhaErrada123", "SenhaNova123", "senha atual")]
    [InlineData("  OUTRO@EXAMPLE.TEST  ", SenhaOriginal, "SenhaNova123", "cadastrado com este e-mail")]
    [InlineData("novo@example.test", SenhaOriginal, "SemNumeros", "A nova senha deve ter")]
    public async Task UpdateProfileAsync_RejeitaDadosInvalidosSemPersistirAlteracoes(
        string email, string senhaAtual, string novaSenha, string motivo)
    {
        await using var banco = BancoEmMemoria.Criar();
        var usuario = CriarUsuario();
        banco.Usuarios.AddRange(usuario, CriarUsuario("outro@example.test"));
        await banco.SaveChangesAsync();
        _senhas.Setup(s => s.VerifyPassword(It.IsAny<string>(), HashOriginal))
            .Returns((string senha, string _) => senha == SenhaOriginal);

        var resultado = await CriarServico(banco).UpdateProfileAsync(usuario.Id, new UpdateProfileRequest
        {
            Nome = "Nome que não deve ser salvo",
            Email = email,
            SenhaAtual = senhaAtual,
            NovaSenha = novaSenha
        });

        Assert.False(resultado.Success);
        Assert.Contains(motivo, resultado.Message, StringComparison.OrdinalIgnoreCase);
        var salvo = await banco.Usuarios.AsNoTracking().SingleAsync(u => u.Id == usuario.Id);
        Assert.Equal(NomeOriginal, salvo.Nome);
        Assert.Equal(EmailOriginal, salvo.Email);
        Assert.Equal(HashOriginal, salvo.SenhaHash);
    }

    [Fact]
    public async Task DeleteAccountAsync_RemoveUsuarioEVinculosDeGaragemAvaliacoesELojas()
    {
        await using var banco = BancoEmMemoria.Criar();
        var usuario = CriarUsuario();
        usuario.TipoUsuario = TipoUsuario.LOJISTA;
        var outroUsuario = CriarUsuario("terceiro@example.test");
        var modelo = new ModeloMoto { Id = 1, Marca = "Honda", Modelo = "CG 160", AnoInicio = 2018 };
        var peca = new Peca { Id = 1, Nome = "Filtro de Óleo", Categoria = "Filtros" };
        var lojaUsuario = new Loja
        {
            UsuarioId = usuario.Id,
            NomeFantasia = "Oficina do Usuário",
            EnderecoCompleto = "Rua A, 10 - Itabaiana/SE",
            Latitude = -10.68m,
            Longitude = -37.42m
        };
        var outraLoja = new Loja
        {
            UsuarioId = outroUsuario.Id,
            NomeFantasia = "Outra Oficina",
            EnderecoCompleto = "Rua B, 20 - Itabaiana/SE",
            Latitude = -10.69m,
            Longitude = -37.43m
        };
        var estoqueUsuario = new EstoqueLoja
        {
            LojaId = lojaUsuario.Id,
            PecaId = peca.Id,
            PrecoVenda = 35m,
            QuantidadeEstoque = 5
        };
        var estatisticaUsuario = new EstatisticaOferta
        {
            EstoqueLojaId = estoqueUsuario.Id,
            Visualizacoes = 10,
            Cliques = 2
        };
        var garagem = new GaragemVirtual
        {
            UsuarioId = usuario.Id,
            ModeloMotoId = modelo.Id,
            AnoFabricacao = 2022,
            Apelido = "Titanzinha"
        };
        var avaliacaoNaOutraLoja = new AvaliacaoLoja
        {
            UsuarioId = usuario.Id,
            LojaId = outraLoja.Id,
            Nota = 5,
            Recomenda = true
        };
        var avaliacaoRecebidaNaLoja = new AvaliacaoLoja
        {
            UsuarioId = outroUsuario.Id,
            LojaId = lojaUsuario.Id,
            Nota = 4,
            Recomenda = true
        };

        banco.AddRange(
            usuario,
            outroUsuario,
            modelo,
            peca,
            lojaUsuario,
            outraLoja,
            estoqueUsuario,
            estatisticaUsuario,
            garagem,
            avaliacaoNaOutraLoja,
            avaliacaoRecebidaNaLoja);
        await banco.SaveChangesAsync();

        _senhas.Setup(s => s.VerifyPassword(SenhaOriginal, HashOriginal)).Returns(true);

        var resultado = await CriarServico(banco).DeleteAccountAsync(usuario.Id, new DeleteAccountRequest
        {
            SenhaAtual = SenhaOriginal
        });

        Assert.True(resultado.Success, resultado.Message);
        Assert.True(resultado.Data);
        Assert.False(await banco.Usuarios.AnyAsync(u => u.Id == usuario.Id));
        Assert.True(await banco.Usuarios.AnyAsync(u => u.Id == outroUsuario.Id));
        Assert.False(await banco.Lojas.AnyAsync(l => l.Id == lojaUsuario.Id));
        Assert.True(await banco.Lojas.AnyAsync(l => l.Id == outraLoja.Id));
        Assert.Empty(await banco.EstoqueLojas.ToListAsync());
        Assert.Empty(await banco.EstatisticasOferta.ToListAsync());
        Assert.Empty(await banco.GaragemVirtual.ToListAsync());
        Assert.Empty(await banco.AvaliacoesLoja.ToListAsync());
        Assert.Single(await banco.Pecas.ToListAsync());
    }

    [Fact]
    public async Task DeleteAccountAsync_RecusaSenhaIncorretaSemRemoverConta()
    {
        await using var banco = BancoEmMemoria.Criar();
        var usuario = CriarUsuario();
        banco.Usuarios.Add(usuario);
        await banco.SaveChangesAsync();

        _senhas.Setup(s => s.VerifyPassword("SenhaErrada123", HashOriginal)).Returns(false);

        var resultado = await CriarServico(banco).DeleteAccountAsync(usuario.Id, new DeleteAccountRequest
        {
            SenhaAtual = "SenhaErrada123"
        });

        Assert.False(resultado.Success);
        Assert.Contains("incorreta", resultado.Message, StringComparison.OrdinalIgnoreCase);
        Assert.True(await banco.Usuarios.AnyAsync(u => u.Id == usuario.Id));
    }

    [Fact]
    public async Task DeleteAccountAsync_RetornaFalhaParaUsuarioInexistente()
    {
        await using var banco = BancoEmMemoria.Criar();

        var resultado = await CriarServico(banco).DeleteAccountAsync(Guid.NewGuid(), new DeleteAccountRequest
        {
            SenhaAtual = SenhaOriginal
        });

        Assert.False(resultado.Success);
        Assert.Contains("não encontrado", resultado.Message, StringComparison.OrdinalIgnoreCase);
    }

    [Fact]
    public async Task LoginRefreshEPerfil_MantemVinculoQuandoLojaEstaDesativada()
    {
        await using var banco = BancoEmMemoria.Criar();
        var usuario = CriarUsuario();
        usuario.TipoUsuario = TipoUsuario.LOJISTA;
        var lojaInativa = new Loja
        {
            UsuarioId = usuario.Id,
            NomeFantasia = "Oficina Pausada",
            EnderecoCompleto = "Rua A, 10 - Itabaiana/SE",
            Latitude = -10.68m,
            Longitude = -37.42m,
            Ativa = false
        };
        banco.Usuarios.Add(usuario);
        banco.Lojas.Add(lojaInativa);
        await banco.SaveChangesAsync();

        _senhas.Setup(s => s.VerifyPassword(SenhaOriginal, HashOriginal)).Returns(true);
        _tokens.Setup(s => s.ValidateRefreshToken("refresh-valido")).Returns(usuario.Id);
        ConfigurarEmissaoDeTokens(usuario, lojaInativa, "access-1", "refresh-1");

        var servico = CriarServico(banco);

        var login = await servico.LoginAsync(new LoginRequest { Email = EmailOriginal, Senha = SenhaOriginal });
        Assert.True(login.Success, login.Message);
        Assert.Equal(lojaInativa.Id, login.Data!.LojaId);
        Assert.Equal("Oficina Pausada", login.Data.NomeLoja);

        var refresh = await servico.RefreshTokenAsync(new RefreshTokenRequest { RefreshToken = "refresh-valido" });
        Assert.True(refresh.Success, refresh.Message);
        Assert.Equal(lojaInativa.Id, refresh.Data!.LojaId);
        Assert.Equal("Oficina Pausada", refresh.Data.NomeLoja);

        var perfil = await servico.GetProfileAsync(usuario.Id);
        Assert.True(perfil.Success, perfil.Message);
        Assert.Equal(lojaInativa.Id, perfil.Data!.LojaId);
        Assert.Equal("Oficina Pausada", perfil.Data.NomeLoja);

        var atualizado = await servico.UpdateProfileAsync(usuario.Id, new UpdateProfileRequest { Nome = "Novo Nome" });
        Assert.True(atualizado.Success, atualizado.Message);
        Assert.Equal(lojaInativa.Id, atualizado.Data!.LojaId);
        Assert.Equal("Oficina Pausada", atualizado.Data.NomeLoja);
    }

    private void ConfigurarEmissaoDeTokens(Usuario usuario, Loja? loja, string accessToken, string refreshToken)
    {
        _tokens.Setup(s => s.GenerateToken(
            It.Is<Usuario>(u => u.Id == usuario.Id),
            It.Is<Loja?>(l => loja == null ? l == null : l != null && l.Id == loja.Id))).Returns(accessToken);
        _tokens.Setup(s => s.GenerateRefreshToken(It.Is<Usuario>(u => u.Id == usuario.Id))).Returns(refreshToken);
        _tokens.Setup(s => s.GetAccessTokenExpirationUtc()).Returns(DateTime.UtcNow.AddHours(24));
        _tokens.Setup(s => s.GetRefreshTokenExpirationUtc()).Returns(DateTime.UtcNow.AddDays(30));
    }

    private AuthService CriarServico(RadarPecasDbContext banco) =>
        new(banco, _senhas.Object, _tokens.Object, Mock.Of<INominatimGeocodingService>());

    private static Usuario CriarUsuario(string email = EmailOriginal) => new()
    {
        Nome = NomeOriginal,
        Email = email,
        SenhaHash = HashOriginal,
        TipoUsuario = TipoUsuario.MOTOCICLISTA
    };
}

