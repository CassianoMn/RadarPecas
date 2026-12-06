using Microsoft.EntityFrameworkCore;
using RadarPecas.Application.DTOs.Auth;
using RadarPecas.Application.DTOs.Common;
using RadarPecas.Application.Interfaces;
using RadarPecas.Domain.Entities;
using RadarPecas.Domain.Enums;

namespace RadarPecas.Application.Services;

public class AuthService : IAuthService
{
    private readonly IApplicationDbContext _context;
    private readonly IPasswordHasherService _passwordHasher;
    private readonly IJwtTokenService _jwtTokenService;
    private readonly INominatimGeocodingService _geocodingService;
    private readonly ActiveUserCache? _activeUserCache;

    public AuthService(
        IApplicationDbContext context,
        IPasswordHasherService passwordHasher,
        IJwtTokenService jwtTokenService,
        INominatimGeocodingService geocodingService,
        ActiveUserCache? activeUserCache = null)
    {
        _context = context;
        _passwordHasher = passwordHasher;
        _jwtTokenService = jwtTokenService;
        _geocodingService = geocodingService;
        _activeUserCache = activeUserCache;
    }

    private static Loja? SelecionarLojaPrincipal(ICollection<Loja> lojas) =>
        lojas.OrderByDescending(l => l.Ativa).ThenBy(l => l.Id).FirstOrDefault();

    private LoginResponse BuildLoginResponse(Usuario usuario, Loja? loja = null) => new()
    {
        Token = _jwtTokenService.GenerateToken(usuario, loja),
        RefreshToken = _jwtTokenService.GenerateRefreshToken(usuario),
        ExpiresAtUtc = _jwtTokenService.GetAccessTokenExpirationUtc(),
        RefreshExpiresAtUtc = _jwtTokenService.GetRefreshTokenExpirationUtc(),
        UserId = usuario.Id,
        Nome = usuario.Nome,
        Email = usuario.Email,
        TipoUsuario = usuario.TipoUsuario.ToString(),
        LojaId = loja?.Id,
        NomeLoja = loja?.NomeFantasia
    };

    private static UserProfileResponse BuildProfileResponse(Usuario usuario)
    {
        var loja = SelecionarLojaPrincipal(usuario.Lojas);
        return new UserProfileResponse
        {
            Id = usuario.Id,
            Nome = usuario.Nome,
            Email = usuario.Email,
            TipoUsuario = usuario.TipoUsuario.ToString(),
            DataCadastro = usuario.DataCadastro,
            LojaId = loja?.Id,
            NomeLoja = loja?.NomeFantasia
        };
    }

    public async Task<ApiResponse<LoginResponse>> LoginAsync(LoginRequest request, CancellationToken cancellationToken = default)
    {
        if (string.IsNullOrWhiteSpace(request.Email) || string.IsNullOrWhiteSpace(request.Senha))
            return ApiResponse<LoginResponse>.Fail("E-mail e senha são obrigatórios.");

        var emailNormalizado = request.Email.Trim().ToLowerInvariant();
        var usuario = await _context.Usuarios
            .AsNoTracking()
            .Include(u => u.Lojas)
            .FirstOrDefaultAsync(u => u.Email.ToLower() == emailNormalizado, cancellationToken);

        if (usuario == null || !_passwordHasher.VerifyPassword(request.Senha, usuario.SenhaHash))
            return ApiResponse<LoginResponse>.Fail("Credenciais inválidas. Verifique seu e-mail e senha.");

        _activeUserCache?.MarkActive(usuario.Id);
        return ApiResponse<LoginResponse>.Ok(BuildLoginResponse(usuario, SelecionarLojaPrincipal(usuario.Lojas)), "Login realizado com sucesso.");
    }

    public async Task<ApiResponse<LoginResponse>> RefreshTokenAsync(RefreshTokenRequest request, CancellationToken cancellationToken = default)
    {
        if (string.IsNullOrWhiteSpace(request.RefreshToken))
            return ApiResponse<LoginResponse>.Fail("Refresh token inválido ou expirado.");

        var userId = _jwtTokenService.ValidateRefreshToken(request.RefreshToken);
        if (!userId.HasValue)
            return ApiResponse<LoginResponse>.Fail("Refresh token inválido ou expirado.");

        var usuario = await _context.Usuarios
            .AsNoTracking()
            .Include(u => u.Lojas)
            .FirstOrDefaultAsync(u => u.Id == userId.Value, cancellationToken);

        if (usuario == null)
            return ApiResponse<LoginResponse>.Fail("Refresh token inválido ou expirado.");

        _activeUserCache?.MarkActive(usuario.Id);
        return ApiResponse<LoginResponse>.Ok(BuildLoginResponse(usuario, SelecionarLojaPrincipal(usuario.Lojas)), "Sessão renovada com sucesso.");
    }

    public async Task<ApiResponse<LoginResponse>> RegisterMotociclistaAsync(RegisterMotociclistaRequest request, CancellationToken cancellationToken = default)
    {
        if (string.IsNullOrWhiteSpace(request.Nome) || string.IsNullOrWhiteSpace(request.Email) || string.IsNullOrWhiteSpace(request.Senha))
            return ApiResponse<LoginResponse>.Fail("Todos os campos obrigatórios devem ser preenchidos.");
        if (!SegurancaValidacao.EmailValido(request.Email))
            return ApiResponse<LoginResponse>.Fail("Informe um e-mail válido.");
        if (!SegurancaValidacao.SenhaForte(request.Senha))
            return ApiResponse<LoginResponse>.Fail("A senha deve ter no mínimo 8 caracteres, com letras e números.");

        var emailNormalizado = request.Email.Trim().ToLowerInvariant();
        if (await _context.Usuarios.AsNoTracking().AnyAsync(u => u.Email.ToLower() == emailNormalizado, cancellationToken))
            return ApiResponse<LoginResponse>.Fail("O e-mail informado já está cadastrado.");

        var usuario = new Usuario
        {
            Nome = request.Nome.Trim(),
            Email = emailNormalizado,
            SenhaHash = _passwordHasher.HashPassword(request.Senha),
            TipoUsuario = TipoUsuario.MOTOCICLISTA,
            DataCadastro = DateTime.UtcNow
        };

        await _context.Usuarios.AddAsync(usuario, cancellationToken);
        await _context.SaveChangesAsync(cancellationToken);
        _activeUserCache?.MarkActive(usuario.Id);

        return ApiResponse<LoginResponse>.Ok(BuildLoginResponse(usuario), "Cadastro de motociclista realizado com sucesso.");
    }

    public async Task<ApiResponse<LoginResponse>> RegisterLojistaAsync(RegisterLojistaRequest request, CancellationToken cancellationToken = default)
    {
        var nomeFantasia = string.IsNullOrWhiteSpace(request.NomeFantasia) ? request.Nome : request.NomeFantasia;
        var nomeUsuario = string.IsNullOrWhiteSpace(request.Nome) ? nomeFantasia : request.Nome;

        if (string.IsNullOrWhiteSpace(nomeUsuario) ||
            string.IsNullOrWhiteSpace(request.Email) ||
            string.IsNullOrWhiteSpace(request.Senha) ||
            string.IsNullOrWhiteSpace(nomeFantasia) ||
            string.IsNullOrWhiteSpace(request.EnderecoCompleto))
            return ApiResponse<LoginResponse>.Fail("Preencha todos os campos obrigatórios (nome da loja, endereço, e-mail e senha).");

        if (!SegurancaValidacao.EmailValido(request.Email))
            return ApiResponse<LoginResponse>.Fail("Informe um e-mail válido.");
        if (!string.IsNullOrWhiteSpace(request.EmailContato) && !SegurancaValidacao.EmailValido(request.EmailContato))
            return ApiResponse<LoginResponse>.Fail("Informe um e-mail de contato válido.");
        if (!SegurancaValidacao.SenhaForte(request.Senha))
            return ApiResponse<LoginResponse>.Fail("A senha deve ter no mínimo 8 caracteres, com letras e números.");
        if (!SegurancaValidacao.FotoUrlValida(request.FotoPerfilUrl))
            return ApiResponse<LoginResponse>.Fail("A foto de perfil informada é inválida. Utilize PNG, JPG, WEBP ou uma URL HTTP(S) válida.");

        var emailNormalizado = request.Email.Trim().ToLowerInvariant();
        if (await _context.Usuarios.AsNoTracking().AnyAsync(u => u.Email.ToLower() == emailNormalizado, cancellationToken))
            return ApiResponse<LoginResponse>.Fail("O e-mail informado já está cadastrado.");

        var cnpjNormalizado = DomainHelpers.NullIfWhiteSpace(request.Cnpj);
        if (cnpjNormalizado != null)
        {
            if (!SegurancaValidacao.CnpjValido(cnpjNormalizado))
                return ApiResponse<LoginResponse>.Fail("CNPJ inválido. Verifique os dígitos informados.");
            if (await DomainHelpers.CnpjJaCadastradoAsync(_context, cnpjNormalizado, null, cancellationToken))
                return ApiResponse<LoginResponse>.Fail("O CNPJ informado já está cadastrado em outra loja.");
        }

        var lat = request.Latitude ?? 0m;
        var lon = request.Longitude ?? 0m;
        if (!SegurancaValidacao.CoordenadasValidas(lat, lon))
        {
            var coords = await _geocodingService.GeocodeAddressAsync(request.EnderecoCompleto, cancellationToken);
            if (!coords.HasValue || !SegurancaValidacao.CoordenadasValidas(coords.Value.Latitude, coords.Value.Longitude))
            {
                return ApiResponse<LoginResponse>.Fail(
                    "Não foi possível localizar o endereço da loja. Informe rua, número, cidade e UF completos ou selecione uma sugestão.");
            }
            (lat, lon) = coords.Value;
        }

        var nomeUsuarioLimpo = nomeUsuario.Trim();
        if (nomeUsuarioLimpo.Length > 100) nomeUsuarioLimpo = nomeUsuarioLimpo[..100];

        var usuario = new Usuario
        {
            Nome = nomeUsuarioLimpo,
            Email = emailNormalizado,
            SenhaHash = _passwordHasher.HashPassword(request.Senha),
            TipoUsuario = TipoUsuario.LOJISTA,
            DataCadastro = DateTime.UtcNow
        };

        var loja = new Loja
        {
            UsuarioId = usuario.Id,
            NomeFantasia = nomeFantasia.Trim(),
            Cnpj = cnpjNormalizado,
            EnderecoCompleto = request.EnderecoCompleto.Trim(),
            Latitude = lat,
            Longitude = lon,
            TelefoneContato = DomainHelpers.NullIfWhiteSpace(request.TelefoneContato),
            EmailContato = DomainHelpers.NullIfWhiteSpace(request.EmailContato) ?? usuario.Email,
            HorariosFuncionamento = DomainHelpers.NormalizarHorariosJson(request.HorariosFuncionamento),
            FotoPerfilUrl = DomainHelpers.NullIfWhiteSpace(request.FotoPerfilUrl),
            Ativa = true
        };

        await _context.ExecuteInTransactionAsync(async ct =>
        {
            await _context.Usuarios.AddAsync(usuario, ct);
            await _context.Lojas.AddAsync(loja, ct);
            await _context.SaveChangesAsync(ct);
        }, cancellationToken);

        _activeUserCache?.MarkActive(usuario.Id);
        return ApiResponse<LoginResponse>.Ok(BuildLoginResponse(usuario, loja), "Cadastro de lojista e estabelecimento realizado com sucesso.");
    }

    public async Task<ApiResponse<UserProfileResponse>> GetProfileAsync(Guid userId, CancellationToken cancellationToken = default)
    {
        var usuario = await _context.Usuarios
            .AsNoTracking()
            .Include(u => u.Lojas)
            .FirstOrDefaultAsync(u => u.Id == userId, cancellationToken);

        return usuario == null
            ? ApiResponse<UserProfileResponse>.Fail("Usuário não encontrado.")
            : ApiResponse<UserProfileResponse>.Ok(BuildProfileResponse(usuario));
    }

    public async Task<ApiResponse<UserProfileResponse>> UpdateProfileAsync(Guid userId, UpdateProfileRequest request, CancellationToken cancellationToken = default)
    {
        var usuario = await _context.Usuarios
            .Include(u => u.Lojas)
            .FirstOrDefaultAsync(u => u.Id == userId, cancellationToken);

        if (usuario == null)
            return ApiResponse<UserProfileResponse>.Fail("Usuário não encontrado.");

        if (!string.IsNullOrWhiteSpace(request.Nome))
            usuario.Nome = request.Nome.Trim();

        if (!string.IsNullOrWhiteSpace(request.Email))
        {
            var emailLimpo = request.Email.Trim().ToLowerInvariant();
            if (!SegurancaValidacao.EmailValido(emailLimpo))
                return ApiResponse<UserProfileResponse>.Fail("Formato de e-mail inválido.");

            if (!emailLimpo.Equals(usuario.Email, StringComparison.OrdinalIgnoreCase))
            {
                var emailJaCadastrado = await _context.Usuarios
                    .AsNoTracking()
                    .AnyAsync(u => u.Email.ToLower() == emailLimpo && u.Id != userId, cancellationToken);

                if (emailJaCadastrado)
                    return ApiResponse<UserProfileResponse>.Fail("Já existe um usuário cadastrado com este e-mail.");

                usuario.Email = emailLimpo;
            }
        }

        if (!string.IsNullOrWhiteSpace(request.NovaSenha))
        {
            if (string.IsNullOrWhiteSpace(request.SenhaAtual) || !_passwordHasher.VerifyPassword(request.SenhaAtual, usuario.SenhaHash))
                return ApiResponse<UserProfileResponse>.Fail("A senha atual informada está incorreta.");
            if (!SegurancaValidacao.SenhaForte(request.NovaSenha))
                return ApiResponse<UserProfileResponse>.Fail("A nova senha deve ter no mínimo 8 caracteres, com letras e números.");

            usuario.SenhaHash = _passwordHasher.HashPassword(request.NovaSenha);
        }

        await _context.SaveChangesAsync(cancellationToken);
        return ApiResponse<UserProfileResponse>.Ok(BuildProfileResponse(usuario), "Perfil atualizado com sucesso.");
    }

    public async Task<ApiResponse<bool>> DeleteAccountAsync(Guid userId, DeleteAccountRequest request, CancellationToken cancellationToken = default)
    {
        if (request == null || string.IsNullOrWhiteSpace(request.SenhaAtual))
            return ApiResponse<bool>.Fail("A senha atual deve ser informada para confirmar a exclusão da conta.");

        var usuario = await _context.Usuarios.FirstOrDefaultAsync(u => u.Id == userId, cancellationToken);
        if (usuario == null)
            return ApiResponse<bool>.Fail("Usuário não encontrado.");

        if (!_passwordHasher.VerifyPassword(request.SenhaAtual, usuario.SenhaHash))
            return ApiResponse<bool>.Fail("A senha atual informada está incorreta.");

        await _context.ExecuteInTransactionAsync(async ct =>
        {
            if (!_context.IsRelationalDatabase)
            {
                var lojasUsuario = await _context.Lojas.Where(l => l.UsuarioId == userId).ToListAsync(ct);
                var lojaIds = lojasUsuario.Select(l => l.Id).ToList();
                await DomainHelpers.RemoverDependenciasLojasEmMemoriaAsync(_context, lojaIds, ct);
                if (lojasUsuario.Count > 0) _context.Lojas.RemoveRange(lojasUsuario);

                var garagens = await _context.GaragemVirtual.Where(g => g.UsuarioId == userId).ToListAsync(ct);
                if (garagens.Count > 0) _context.GaragemVirtual.RemoveRange(garagens);

                var avaliacoesUsuario = await _context.AvaliacoesLoja
                    .Where(a => a.UsuarioId == userId && !lojaIds.Contains(a.LojaId))
                    .ToListAsync(ct);
                if (avaliacoesUsuario.Count > 0) _context.AvaliacoesLoja.RemoveRange(avaliacoesUsuario);
            }

            _context.Usuarios.Remove(usuario);
            await _context.SaveChangesAsync(ct);
        }, cancellationToken);

        _activeUserCache?.Invalidate(userId);
        return ApiResponse<bool>.Ok(true, "Conta excluída permanentemente com sucesso.");
    }
}
