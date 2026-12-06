using System.Globalization;
using System.Security.Claims;
using System.Text;
using System.Threading.RateLimiting;
using Microsoft.AspNetCore.Authentication.JwtBearer;
using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;
using Microsoft.Extensions.FileProviders;
using Microsoft.IdentityModel.Tokens;
using Microsoft.OpenApi.Models;
using RadarPecas.Api.Middlewares;
using RadarPecas.Application.DTOs.Common;
using RadarPecas.Application.Interfaces;
using RadarPecas.Application.Services;
using RadarPecas.Infrastructure.Data;
using RadarPecas.Infrastructure.Services;
using Serilog;
using Serilog.Events;

CultureInfo.DefaultThreadCurrentCulture = CultureInfo.InvariantCulture;
CultureInfo.DefaultThreadCurrentUICulture = CultureInfo.InvariantCulture;

var builder = WebApplication.CreateBuilder(args);

builder.Host.UseSerilog((context, _, configuration) =>
{
    configuration
        .ReadFrom.Configuration(context.Configuration)
        .MinimumLevel.Override("Microsoft.AspNetCore", LogEventLevel.Warning)
        .MinimumLevel.Override("Microsoft.EntityFrameworkCore.Database.Command", LogEventLevel.Warning)
        .Enrich.FromLogContext()
        .WriteTo.Console(
            outputTemplate: "[{Timestamp:HH:mm:ss} {Level:u3}] {Message:lj} {Properties:j}{NewLine}{Exception}");
});

var connectionString = Environment.GetEnvironmentVariable("DATABASE_URL")
    ?? builder.Configuration.GetConnectionString("DefaultConnection");

if (string.IsNullOrWhiteSpace(connectionString))
    throw new InvalidOperationException("Connection string não configurada. Defina DATABASE_URL ou ConnectionStrings:DefaultConnection.");

builder.Services.AddDbContext<RadarPecasDbContext>(options =>
    options.UseNpgsql(connectionString).UseSnakeCaseNamingConvention());

builder.Services.AddMemoryCache(options => options.SizeLimit = 2048);
builder.Services.AddResponseCompression(options => options.EnableForHttps = true);

builder.Services.AddScoped<IApplicationDbContext>(sp => sp.GetRequiredService<RadarPecasDbContext>());
builder.Services.AddSingleton<ActiveUserCache>();
builder.Services.AddSingleton<IPasswordHasherService>(_ => new PasswordHasherService());
builder.Services.AddSingleton<IJwtTokenService, JwtTokenService>();
builder.Services.AddSingleton<IGeolocationService, GeolocationService>();
builder.Services.AddHttpClient<INominatimGeocodingService, NominatimGeocodingService>(client =>
    client.Timeout = TimeSpan.FromSeconds(8));

builder.Services.AddScoped<IAuthService, AuthService>();
builder.Services.AddScoped<IModeloMotoService, ModeloMotoService>();
builder.Services.AddScoped<IGaragemService, GaragemService>();
builder.Services.AddScoped<IPecaService, PecaService>();
builder.Services.AddScoped<IEstoqueService, EstoqueService>();
builder.Services.AddScoped<ICompatibilidadeService, CompatibilidadeService>();
builder.Services.AddScoped<IBuscaRecomendacaoService, BuscaRecomendacaoService>();
builder.Services.AddScoped<ILojaService, LojaService>();
builder.Services.AddScoped<IAvaliacaoService, AvaliacaoService>();
builder.Services.AddScoped<IEstatisticaService, EstatisticaService>();

var allowedOrigins = builder.Configuration.GetSection("Cors:AllowedOrigins").Get<string[]>() ?? [];
builder.Services.AddCors(options =>
{
    options.AddPolicy("DefaultCorsPolicy", policy =>
    {
        if (allowedOrigins.Length > 0)
            policy.WithOrigins(allowedOrigins).AllowAnyHeader().AllowAnyMethod().AllowCredentials();
        else
            policy.WithOrigins([]);
    });
});

static RateLimitPartition<string> CreateIpFixedWindow(HttpContext ctx, int permitLimit) =>
    RateLimitPartition.GetFixedWindowLimiter(
        ctx.Connection.RemoteIpAddress?.ToString() ?? "unknown",
        _ => new FixedWindowRateLimiterOptions
        {
            PermitLimit = permitLimit,
            Window = TimeSpan.FromMinutes(1),
            QueueLimit = 0
        });

builder.Services.AddRateLimiter(options =>
{
    options.RejectionStatusCode = StatusCodes.Status429TooManyRequests;
    options.AddPolicy("busca", ctx => CreateIpFixedWindow(ctx, 60));
    options.AddPolicy("metricas", ctx => CreateIpFixedWindow(ctx, 120));
});

var jwtSecret = builder.Configuration["Jwt:Secret"];
var jwtIssuer = builder.Configuration["Jwt:Issuer"] ?? "RadarPecasAPI";
var jwtAudience = builder.Configuration["Jwt:Audience"] ?? "RadarPecasApp";

if (string.IsNullOrWhiteSpace(jwtSecret) || jwtSecret.Length < 32)
    throw new InvalidOperationException("Jwt:Secret não configurado (mínimo 32 caracteres). Defina via variável de ambiente ou appsettings de desenvolvimento.");

builder.Services.AddAuthentication(JwtBearerDefaults.AuthenticationScheme)
    .AddJwtBearer(options =>
    {
        options.RequireHttpsMetadata = !builder.Environment.IsDevelopment();
        options.SaveToken = true;
        options.TokenValidationParameters = new TokenValidationParameters
        {
            ValidateIssuerSigningKey = true,
            IssuerSigningKey = new SymmetricSecurityKey(Encoding.UTF8.GetBytes(jwtSecret)),
            ValidateIssuer = true,
            ValidIssuer = jwtIssuer,
            ValidateAudience = true,
            ValidAudience = jwtAudience,
            ValidateLifetime = true,
            ClockSkew = TimeSpan.Zero
        };
        options.Events = new JwtBearerEvents
        {
            OnTokenValidated = async context =>
            {
                var tokenType = context.Principal?.FindFirst(JwtTokenService.TokenTypeClaim)?.Value;
                if (string.Equals(tokenType, JwtTokenService.RefreshTokenType, StringComparison.Ordinal))
                {
                    context.Fail("Refresh token não pode ser usado como token de acesso.");
                    return;
                }

                var userIdStr = context.Principal?.FindFirst(ClaimTypes.NameIdentifier)?.Value;
                if (!Guid.TryParse(userIdStr, out var userId))
                {
                    context.Fail("Token de autenticação inválido.");
                    return;
                }

                var userCache = context.HttpContext.RequestServices.GetRequiredService<ActiveUserCache>();
                if (userCache.IsKnownActive(userId)) return;

                var db = context.HttpContext.RequestServices.GetRequiredService<IApplicationDbContext>();
                var usuarioExiste = await db.Usuarios
                    .AsNoTracking()
                    .AnyAsync(u => u.Id == userId, context.HttpContext.RequestAborted);

                if (usuarioExiste)
                    userCache.MarkActive(userId);
                else
                    context.Fail("Conta encerrada ou usuário inexistente.");
            }
        };
    });

builder.Services.AddAuthorization();

builder.Services.AddControllers()
    .ConfigureApiBehaviorOptions(options =>
    {
        options.InvalidModelStateResponseFactory = context =>
        {
            var errors = context.ModelState.Values
                .SelectMany(v => v.Errors)
                .Select(e => string.IsNullOrWhiteSpace(e.ErrorMessage) ? "Campo inválido." : e.ErrorMessage)
                .Distinct()
                .ToList();
            return new BadRequestObjectResult(ApiResponse<object>.Fail(errors.FirstOrDefault() ?? "Dados da requisição inválidos.", errors));
        };
    });

builder.Services.AddEndpointsApiExplorer();
builder.Services.AddSwaggerGen(c =>
{
    c.SwaggerDoc("v1", new OpenApiInfo
    {
        Title = "RadarPeças API",
        Version = "v1",
        Description = "API RESTful do RadarPeças — Plataforma de Geolocalização e Recomendação Inteligente de Motopeças (TCC UFS)."
    });

    var securityScheme = new OpenApiSecurityScheme
    {
        Name = "Authorization",
        Description = "Insira o token JWT no formato: Bearer {seu_token}",
        In = ParameterLocation.Header,
        Type = SecuritySchemeType.Http,
        Scheme = "Bearer",
        BearerFormat = "JWT",
        Reference = new OpenApiReference { Id = JwtBearerDefaults.AuthenticationScheme, Type = ReferenceType.SecurityScheme }
    };

    c.AddSecurityDefinition(JwtBearerDefaults.AuthenticationScheme, securityScheme);
    c.AddSecurityRequirement(new OpenApiSecurityRequirement { { securityScheme, [] } });
});

var app = builder.Build();

using (var scope = app.Services.CreateScope())
{
    var logger = scope.ServiceProvider.GetRequiredService<ILogger<Program>>();
    try
    {
        var dbContext = scope.ServiceProvider.GetRequiredService<RadarPecasDbContext>();
        if (dbContext.Database.IsRelational())
        {
            logger.LogInformation("Verificando estrutura do banco de dados...");
            await DatabaseInitializer.InitializeAsync(dbContext, logger);
        }
    }
    catch (Exception ex)
    {
        logger.LogWarning("Não foi possível conectar ao banco de dados no momento da inicialização: {Message}.", ex.Message);
    }
}

app.UseMiddleware<GlobalExceptionMiddleware>();
app.UseResponseCompression();

app.UseSerilogRequestLogging(options =>
{
    options.GetLevel = (httpContext, _, ex) =>
    {
        if (ex is not null || httpContext.Response.StatusCode >= 500) return LogEventLevel.Error;
        if (httpContext.Request.Path.StartsWithSegments("/api/health")) return LogEventLevel.Debug;
        return httpContext.Response.StatusCode >= 400 ? LogEventLevel.Warning : LogEventLevel.Information;
    };
    options.EnrichDiagnosticContext = (diagnosticContext, httpContext) =>
    {
        var userId = httpContext.User?.FindFirst(ClaimTypes.NameIdentifier)?.Value;
        if (!string.IsNullOrWhiteSpace(userId)) diagnosticContext.Set("UserId", userId);
        diagnosticContext.Set("RequestHost", httpContext.Request.Host.Value);
    };
});

if (app.Environment.IsDevelopment())
{
    app.UseSwagger();
    app.UseSwaggerUI(c => c.SwaggerEndpoint("/swagger/v1/swagger.json", "RadarPeças API v1"));
}

app.UseHttpsRedirection();

var seedAssetsDir = Path.Combine(AppContext.BaseDirectory, "SeedAssets");
if (Directory.Exists(seedAssetsDir))
{
    app.UseStaticFiles(new StaticFileOptions
    {
        FileProvider = new PhysicalFileProvider(seedAssetsDir),
        RequestPath = "/seed",
        OnPrepareResponse = ctx => ctx.Context.Response.Headers.CacheControl = "public,max-age=2592000"
    });
}

app.UseCors("DefaultCorsPolicy");
app.UseAuthentication();
app.UseAuthorization();
app.UseRateLimiter();
app.MapControllers();

app.MapGet("/api/health", () => Results.Ok(new
{
    status = "Healthy",
    service = "RadarPeças API",
    version = "1.0.0",
    environment = app.Environment.EnvironmentName,
    timestamp = DateTime.UtcNow
}))
.WithName("HealthCheck")
.WithOpenApi();

app.Run();

public partial class Program { }
