using System.Text.Json;
using Microsoft.EntityFrameworkCore;
using Moq;
using RadarPecas.Application.DTOs.Avaliacoes;
using RadarPecas.Application.DTOs.Busca;
using RadarPecas.Application.DTOs.Estoque;
using RadarPecas.Application.DTOs.Lojas;
using RadarPecas.Application.Interfaces;
using RadarPecas.Application.Services;
using RadarPecas.Domain.Entities;
using RadarPecas.Domain.Enums;
using RadarPecas.Infrastructure.Services;

namespace RadarPecas.Tests.PropertyTesting;

/// <summary>
/// Testes baseados em propriedades (PBT) derivados diretamente dos bugs históricos
/// corrigidos no histórico Git do RadarPeças (segurança P0 #26, isolamento de loja
/// inativa #71, geolocalização #15/#42, vigência de promoções, JSONB e garagem).
/// </summary>
public class HistoricalBugsPropertyTests
{
    private readonly GeolocationService _geo = new();

    [Fact]
    public void CnpjValido_AceitaGeradosRejeitaMutacoesERepeticoesEIgnoraMascara()
    {
        PropCheck.ForAll(
            "SegurancaValidacao.CnpjValido",
            gen => (Cnpj: gen.ValidCnpj(formatted: gen.Bool()), FlipPos: gen.Int(0, 13), FlipDelta: gen.Int(1, 9)),
            sample =>
            {
                Assert.True(SegurancaValidacao.CnpjValido(sample.Cnpj));

                var raw = SegurancaValidacao.ApenasDigitos(sample.Cnpj);
                Assert.Equal(14, raw.Length);
                Assert.True(SegurancaValidacao.CnpjValido(raw));
                Assert.True(SegurancaValidacao.CnpjValido(SegurancaValidacao.FormatarCnpj(raw)));

                // Mutar qualquer dígito verificador (posições 12 ou 13) SEMPRE invalida o CNPJ
                var dvPos = sample.FlipPos % 2 == 0 ? 12 : 13;
                var dvMut = raw.ToCharArray();
                dvMut[dvPos] = (char)('0' + ((dvMut[dvPos] - '0' + sample.FlipDelta) % 10));
                Assert.False(SegurancaValidacao.CnpjValido(new string(dvMut)));

                // Teorema mod-11: mutar qualquer dígito 0..13 invalida sempre que !(dv1==0 && dv2==0)
                // (quando dv1==0 && dv2==0 existe colisão real da Receita Federal porque restos {0,1} mapeiam ambos para 0,
                //  como no contraexemplo 87.594.964/8890-00 vs 67.594.964/8890-00).
                if (raw[12] != '0' || raw[13] != '0')
                {
                    var chars = raw.ToCharArray();
                    chars[sample.FlipPos] = (char)('0' + ((chars[sample.FlipPos] - '0' + sample.FlipDelta) % 10));
                    Assert.False(SegurancaValidacao.CnpjValido(new string(chars)));
                }
            },
            iterations: 250);

        // Documenta o contraexemplo matemático real de colisão mod-11 (ambos válidos diferindo em 1 dígito)
        Assert.True(SegurancaValidacao.CnpjValido("87.594.964/8890-00"));
        Assert.True(SegurancaValidacao.CnpjValido("67.594.964/8890-00"));

        for (var d = 0; d <= 9; d++)
        {
            Assert.False(SegurancaValidacao.CnpjValido(new string((char)('0' + d), 14)));
        }
    }

    [Fact]
    public void SenhaForte_EquivaleExatamenteAOitoCaracteresComLetraEDigito()
    {
        PropCheck.ForAll(
            "SegurancaValidacao.SenhaForte (issue #26)",
            gen => gen.ArbitraryText(24),
            senha =>
            {
                var esperado = senha.Length >= SegurancaValidacao.SenhaTamanhoMinimo
                    && senha.Any(char.IsLetter)
                    && senha.Any(char.IsDigit);
                Assert.Equal(esperado, SegurancaValidacao.SenhaForte(senha));
            },
            iterations: 300,
            edgeCases: ["", "1234567", "abcdefgh", "12345678", "abcdefg1", "Á1234567"]);
    }

    [Fact]
    public void EmailValido_RejeitaDominiosMalformadosEEspacos()
    {
        string[] invalidos =
        [
            "", "   ", "sem-arroba", "a@b", "a@b.c", "a@.com", "a@b..com",
            "a@-b.com", "a@b-.com", "a@b.com.", "a b@c.com", "a@b.com\n"
        ];
        foreach (var bad in invalidos)
            Assert.False(SegurancaValidacao.EmailValido(bad), $"Esperava rejeitar: {bad}");

        PropCheck.ForAll(
            "SegurancaValidacao.EmailValido",
            gen =>
            {
                var local = gen.StringFrom("abcdefghijklmnopqrstuvwxyz0123456789._-", 2, 12).Trim('.');
                if (local.Length == 0 || local.Contains("..")) local = "user1";
                var domain = gen.StringFrom("abcdefghijklmnopqrstuvwxyz0123456789", 2, 10);
                var tld = gen.StringFrom("abcdefghijklmnopqrstuvwxyz", 2, 4);
                return $"{local}@{domain}.{tld}";
            },
            email => Assert.True(SegurancaValidacao.EmailValido(email)),
            iterations: 200);
    }

    [Fact]
    public void FotoUrlValida_BloqueiaXssTraversalSvgEBase64Corrompido()
    {
        string[] maliciosos =
        [
            "javascript:alert(1)",
            "vbscript:msgbox(1)",
            "file:///etc/passwd",
            "blob:https://radarpecas.com/abc",
            "data:image/svg+xml;base64,PHN2Zz48L3N2Zz4=",
            "data:text/html;base64,PHNjcmlwdD4=",
            "data:image/png;base64,",
            "data:image/png;base64,!!!invalid!!!",
            "/seed/.",
            "/seed/..",
            "/seed/../etc/passwd",
            "/seed/sub/img.webp",
            "/outro/foto.png",
            "ftp://example.com/foto.png"
        ];
        foreach (var bad in maliciosos)
            Assert.False(SegurancaValidacao.FotoUrlValida(bad), $"Esperava bloquear: {bad}");

        PropCheck.ForAll(
            "SegurancaValidacao.FotoUrlValida (91a3f42 / #26)",
            gen =>
            {
                var kind = gen.Int(0, 3);
                return kind switch
                {
                    0 => $"/seed/{gen.StringFrom("abcdefghijklmnopqrstuvwxyz0123456789_-", 1, 16)}.webp",
                    1 => $"https://cdn.radarpecas.test/{gen.StringFrom("abcdefghijklmnopqrstuvwxyz0123456789", 3, 12)}.jpg",
                    2 => $"data:image/{gen.Pick<string>(["png", "jpeg", "jpg", "webp"])};base64,{Convert.ToBase64String([(byte)gen.Int(1, 255), (byte)gen.Int(0, 255), (byte)gen.Int(0, 255)])}",
                    _ => "   "
                };
            },
            url => Assert.True(SegurancaValidacao.FotoUrlValida(url)),
            iterations: 200);
    }

    [Fact]
    public void Geolocation_HaversineSatisfazAxiomasDeMetricaEAntipodas()
    {
        PropCheck.ForAll<(decimal Lat1, decimal Lon1, decimal Lat2, decimal Lon2, decimal Lat3, decimal Lon3)>(
            "GeolocationService.CalcularDistanciaKm (metric + antipodes)",
            gen => (
                Math.Round((decimal)gen.Double(-90.0, 90.0), 5),
                Math.Round((decimal)gen.Double(-180.0, 180.0), 5),
                Math.Round((decimal)gen.Double(-90.0, 90.0), 5),
                Math.Round((decimal)gen.Double(-180.0, 180.0), 5),
                Math.Round((decimal)gen.Double(-90.0, 90.0), 5),
                Math.Round((decimal)gen.Double(-180.0, 180.0), 5)
            ),
            s =>
            {
                var d11 = _geo.CalcularDistanciaKm(s.Lat1, s.Lon1, s.Lat1, s.Lon1);
                var d12 = _geo.CalcularDistanciaKm(s.Lat1, s.Lon1, s.Lat2, s.Lon2);
                var d21 = _geo.CalcularDistanciaKm(s.Lat2, s.Lon2, s.Lat1, s.Lon1);
                var d23 = _geo.CalcularDistanciaKm(s.Lat2, s.Lon2, s.Lat3, s.Lon3);
                var d13 = _geo.CalcularDistanciaKm(s.Lat1, s.Lon1, s.Lat3, s.Lon3);

                Assert.Equal(0m, d11);
                Assert.InRange(d12, 0m, 20_020m);
                Assert.Equal(d12, d21);
                // Tolerância de 0.03 km pelo arredondamento a 2 casas decimais em cada termo
                Assert.True(d13 <= d12 + d23 + 0.03m, $"Desigualdade triangular violada: {d13} > {d12} + {d23}");

                // Antípoda exata não pode lançar OverflowException / NaN
                var antiLon = s.Lon1 > 0m ? s.Lon1 - 180m : s.Lon1 + 180m;
                var dAnti = _geo.CalcularDistanciaKm(s.Lat1, s.Lon1, -s.Lat1, antiLon);
                Assert.InRange(dAnti, 20_000m, 20_020m);
            },
            iterations: 250,
            edgeCases:
            [
                (0m, 0m, 0m, 180m, 90m, 0m),
                (-90m, -180m, 90m, 180m, 0m, 0m),
                (-10.9167m, -37.05m, 10.9167m, 142.95m, -10.68m, -37.42m)
            ]);
    }

    [Fact]
    public void Geolocation_BoundingBoxNuncaGeraFalsoNegativoIncluindoPolosEAntimeridiano()
    {
        PropCheck.ForAll<(decimal Lat, decimal Lon, decimal Raio, decimal PLat, decimal PLon)>(
            "GeolocationService.CalcularBoundingBox zero false-negatives (#15/#42)",
            gen =>
            {
                var lat = Math.Round((decimal)gen.Double(-89.5, 89.5), 5);
                var lon = Math.Round((decimal)gen.Double(-180.0, 180.0), 5);
                var raio = Math.Round((decimal)gen.Double(0.5, 500.0), 2);
                var dLat = Math.Round((decimal)gen.Double(-5.0, 5.0), 5);
                var dLon = Math.Round((decimal)gen.Double(-15.0, 15.0), 5);
                var pLat = Math.Clamp(lat + dLat, -90m, 90m);
                var pLonRaw = lon + dLon;
                var pLon = pLonRaw > 180m ? pLonRaw - 360m : pLonRaw < -180m ? pLonRaw + 360m : pLonRaw;
                return (lat, lon, raio, pLat, pLon);
            },
            s =>
            {
                var box = _geo.CalcularBoundingBox(s.Lat, s.Lon, s.Raio);
                Assert.True(box.MinLat <= box.MaxLat);
                Assert.True(box.MinLon <= box.MaxLon);
                Assert.InRange(box.MinLat, -90m, 90m);
                Assert.InRange(box.MaxLat, -90m, 90m);
                Assert.InRange(box.MinLon, -180m, 180m);
                Assert.InRange(box.MaxLon, -180m, 180m);

                var dist = _geo.CalcularDistanciaKm(s.Lat, s.Lon, s.PLat, s.PLon);
                if (dist <= s.Raio)
                {
                    Assert.True(
                        s.PLat >= box.MinLat && s.PLat <= box.MaxLat &&
                        s.PLon >= box.MinLon && s.PLon <= box.MaxLon,
                        $"Falso negativo: ponto ({s.PLat},{s.PLon}) a {dist}km <= {s.Raio}km fora de {box}");
                }
            },
            iterations: 350,
            edgeCases:
            [
                (0m, 179.95m, 50m, 0m, -179.95m),
                (89.8m, 0m, 100m, 89.5m, 170m),
                (-89.8m, 45m, 100m, -89.4m, -120m),
                (0m, 0m, 10m, 0.05m, 0.05m)
            ]);
    }

    [Fact]
    public void DomainHelpers_NormalizacaoJsonSempreProduzJsonbValidoEPaginacaoLimitada()
    {
        PropCheck.ForAll<(string Text, int Page, int PageSize)>(
            "DomainHelpers JSONB + Paginacao (91a3f42 / a791fe0)",
            gen => (gen.ArbitraryText(64), gen.Int(-50, 500), gen.Int(-20, 500)),
            s =>
            {
                var spec = DomainHelpers.NormalizarEspecificacoesJson(s.Text);
                if (spec is not null)
                {
                    using var doc = JsonDocument.Parse(spec);
                    Assert.NotNull(doc);
                }

                var hor = DomainHelpers.NormalizarHorariosJson(s.Text, usarPadraoQuandoVazio: true);
                Assert.False(string.IsNullOrWhiteSpace(hor));
                using (var doc = JsonDocument.Parse(hor))
                {
                    Assert.NotNull(doc);
                }

                var (page, pageSize) = DomainHelpers.NormalizarPaginacao(s.Page, s.PageSize, 10);
                Assert.True(page >= 1);
                Assert.InRange(pageSize, 1, 100);
            },
            iterations: 250,
            edgeCases:
            [
                ("{cor: azul", 0, 0),
                ("\"texto solto", -1, 1000),
                ("[1,2,", 1, -5),
                ("{\"ok\":true}", 2, 20),
                ("   ", 0, 101)
            ]);
    }

    [Fact]
    public async Task ScoreRecomendacao_LimitadoEmZeroUmEMonotonicoNosFatores()
    {
        await using var banco = BancoEmMemoria.Criar();
        var busca = new BuscaRecomendacaoService(banco, _geo, new CompatibilidadeService(banco));

        PropCheck.ForAll(
            "BuscaRecomendacaoService.CalcularScoreRecomendacao",
            gen =>
            {
                var p1 = gen.Decimal(1m, 500m);
                var p2 = p1 + gen.Decimal(1m, 500m);
                var maxDist = gen.Decimal(1m, 200m);
                var d1 = gen.Decimal(0m, maxDist * 0.5m);
                var d2 = d1 + gen.Decimal(0.5m, maxDist * 0.5m);
                var nota1 = gen.Double(0.0, 2.5);
                var nota2 = nota1 + gen.Double(0.5, 2.5);
                return (p1, p2, d1, d2, maxDist, nota1, nota2);
            },
            s =>
            {
                var scoreBarato = busca.CalcularScoreRecomendacao(s.p1, s.p1, s.p2, s.d1, s.maxDist, s.nota1, false);
                var scoreCaro = busca.CalcularScoreRecomendacao(s.p2, s.p1, s.p2, s.d1, s.maxDist, s.nota1, false);
                var scoreLonge = busca.CalcularScoreRecomendacao(s.p1, s.p1, s.p2, s.d2, s.maxDist, s.nota1, false);
                var scoreMelhorNota = busca.CalcularScoreRecomendacao(s.p1, s.p1, s.p2, s.d1, s.maxDist, s.nota2, false);
                var scorePromo = busca.CalcularScoreRecomendacao(s.p1, s.p1, s.p2, s.d1, s.maxDist, s.nota1, true);

                foreach (var sc in new[] { scoreBarato, scoreCaro, scoreLonge, scoreMelhorNota, scorePromo })
                    Assert.InRange(sc, 0.0, 1.0);

                Assert.True(scoreBarato >= scoreCaro);
                Assert.True(scoreBarato >= scoreLonge);
                Assert.True(scoreMelhorNota >= scoreBarato);
                Assert.True(scorePromo >= scoreBarato);
            },
            iterations: 250);
    }

    [Fact]
    public void Nominatim_NormalizarEnderecoEhIdempotenteERemoverBairroNaoGeraVazio()
    {
        PropCheck.ForAll(
            "NominatimGeocodingService.NormalizarEnderecoParaGeocodificacao (idempotencia #42)",
            gen =>
            {
                var prefix = gen.Pick<string>(["Av.", "R.", "Rod.", "Dr.", "Tv.", "Rua", ""]);
                var body = gen.ArbitraryText(30);
                var suffix = gen.Pick<string>(["", ", s/n", " s/n,", " - Centro, Aracaju - SE", " ,"]);
                return $"{prefix} {body}{suffix}";
            },
            entrada =>
            {
                var once = NominatimGeocodingService.NormalizarEnderecoParaGeocodificacao(entrada);
                var twice = NominatimGeocodingService.NormalizarEnderecoParaGeocodificacao(once);
                Assert.Equal(once, twice);

                var semBairro = NominatimGeocodingService.RemoverBairroDoEndereco(once);
                if (semBairro is not null)
                    Assert.False(string.IsNullOrWhiteSpace(semBairro));
            },
            iterations: 250,
            edgeCases: ["Av.s/n", "R.,", "Av. Beira Mar, s/n - Atalaia, Aracaju - SE", "   "]);
    }

    [Fact]
    public void Garagem_LimitesAnoPermitidosSempreRespeitamFaixaValida()
    {
        PropCheck.ForAll<(int? Inicio, int? Fim, int AnoUtc)>(
            "GaragemService.ObterLimitesAnoPermitidos (3ccd35c)",
            gen => (
                gen.Bool() ? (int?)gen.Int(1800, 2100) : null,
                gen.Bool() ? (int?)gen.Int(1800, 2100) : null,
                gen.Int(2020, 2035)
            ),
            s =>
            {
                var modelo = new ModeloMoto { Marca = "Honda", Modelo = "CG", AnoInicio = s.Inicio, AnoFim = s.Fim };
                var (minAno, maxAno) = GaragemService.ObterLimitesAnoPermitidos(modelo, s.AnoUtc);
                Assert.InRange(minAno, GaragemService.AnoMinimoGlobal, s.AnoUtc + 2);
                Assert.InRange(maxAno, GaragemService.AnoMinimoGlobal, s.AnoUtc + 2);
                Assert.True(minAno <= maxAno, $"minAno ({minAno}) > maxAno ({maxAno})");
            },
            iterations: 250,
            edgeCases:
            [
                (2050, 1940, 2026),
                (1900, 1900, 2026),
                (null, 1930, 2026),
                (2025, 2010, 2026)
            ]);
    }

    [Fact]
    public async Task LojaInativa_NuncaVazaEmRotasPublicasMasDonoMantemAcesso()
    {
        await PropCheck.ForAllAsync(
            "Isolamento de loja inativa (issue #71 / b7f428b)",
            gen => (Ativa: gen.Bool(), Preco: gen.Decimal(10m, 400m), Estoque: gen.Int(1, 20)),
            async s =>
            {
                await using var banco = BancoEmMemoria.Criar();
                var dono = new Usuario { Nome = "Dono", Email = $"dono_{Guid.NewGuid():N}@test.com", SenhaHash = "x", TipoUsuario = TipoUsuario.LOJISTA };
                var terceiro = new Usuario { Nome = "Cliente", Email = $"cli_{Guid.NewGuid():N}@test.com", SenhaHash = "x", TipoUsuario = TipoUsuario.MOTOCICLISTA };
                var peca = new Peca { Nome = "Pastilha Prop", Categoria = "Freios" };
                banco.Usuarios.AddRange(dono, terceiro);
                banco.Pecas.Add(peca);

                var loja = new Loja
                {
                    UsuarioId = dono.Id,
                    NomeFantasia = "Loja Prop",
                    EnderecoCompleto = "Rua Teste, 100",
                    Latitude = -10.9167m,
                    Longitude = -37.0500m,
                    Ativa = s.Ativa
                };
                banco.Lojas.Add(loja);
                var item = new EstoqueLoja
                {
                    LojaId = loja.Id,
                    PecaId = peca.Id,
                    PrecoVenda = s.Preco,
                    QuantidadeEstoque = s.Estoque
                };
                banco.EstoqueLojas.Add(item);
                await banco.SaveChangesAsync();

                var geocoder = new Mock<INominatimGeocodingService>();
                var lojaSvc = new LojaService(banco, _geo, geocoder.Object);
                var estoqueSvc = new EstoqueService(banco, _geo);
                var buscaSvc = new BuscaRecomendacaoService(banco, _geo, new CompatibilidadeService(banco));
                var avalSvc = new AvaliacaoService(banco);

                var pubLoja = await lojaSvc.ObterLojaPorIdAsync(loja.Id);
                var donoLoja = await lojaSvc.ObterLojaPorUsuarioIdAsync(dono.Id);
                var listaLojas = await lojaSvc.ListarLojasAsync();
                var pubItem = await estoqueSvc.ObterPorIdAsync(item.Id, solicitanteUsuarioId: terceiro.Id);
                var donoItem = await estoqueSvc.ObterPorIdAsync(item.Id, solicitanteUsuarioId: dono.Id);
                var buscaRes = await buscaSvc.BuscarOfertasAsync(new BuscaFiltrosRequest { Page = 1, PageSize = 10 });
                var avalRes = await avalSvc.ObterAvaliacoesLojaAsync(loja.Id, solicitanteUsuarioId: terceiro.Id);

                Assert.True(donoLoja.Success);
                Assert.True(donoItem.Success);
                Assert.Equal(s.Ativa, pubLoja.Success);
                Assert.Equal(s.Ativa, pubItem.Success);
                Assert.Equal(s.Ativa, avalRes.Success);
                Assert.Equal(s.Ativa ? 1 : 0, listaLojas.Data!.Count);
                Assert.Equal(s.Ativa ? 1 : 0, buscaRes.Data!.Ofertas.TotalCount);
            },
            iterations: 20);
    }

    [Fact]
    public async Task EstoqueEPromocao_PreservamInvariantesEmSequenciasDeMutacoesEDashboardBate()
    {
        var hoje = DateOnly.FromDateTime(DateTime.UtcNow);
        await PropCheck.ForAllAsync(
            "Invariantes de Estoque + Promocao + Dashboard.TotalOfertasAtivas (ead4ff5 / 91a3f42)",
            gen => (
                PrecoInicial: gen.Decimal(20m, 500m),
                PrecoPromo: gen.Decimal(-10m, 600m),
                EmPromocao: gen.Bool(),
                OffsetInicio: gen.Int(-10, 10),
                OffsetFim: gen.Int(-10, 10),
                NovoPreco: gen.Decimal(-5m, 500m),
                NovaQtd: gen.Int(-3, 25),
                NovoAlerta: gen.Int(-2, 10)
            ),
            async s =>
            {
                await using var banco = BancoEmMemoria.Criar();
                var dono = new Usuario { Nome = "Lojista", Email = $"l_{Guid.NewGuid():N}@test.com", SenhaHash = "x", TipoUsuario = TipoUsuario.LOJISTA };
                var peca = new Peca { Nome = "Disco Prop", Categoria = "Freios" };
                banco.Usuarios.Add(dono);
                banco.Pecas.Add(peca);
                var loja = new Loja { UsuarioId = dono.Id, NomeFantasia = "Oficina Prop", EnderecoCompleto = "Rua A, 1", Latitude = -10.9m, Longitude = -37.0m, Ativa = true };
                banco.Lojas.Add(loja);
                await banco.SaveChangesAsync();

                var estoqueSvc = new EstoqueService(banco, _geo);
                var lojaSvc = new LojaService(banco, _geo, new Mock<INominatimGeocodingService>().Object);

                var add = await estoqueSvc.AdicionarEstoqueAsync(new CreateEstoqueRequest
                {
                    LojaId = loja.Id,
                    PecaId = peca.Id,
                    PrecoVenda = s.PrecoInicial,
                    QuantidadeEstoque = 5,
                    AlertaEstoqueMinimo = 2,
                    EmPromocao = s.EmPromocao,
                    PrecoPromocional = s.PrecoPromo,
                    DataInicioPromocao = hoje.AddDays(s.OffsetInicio),
                    DataFimPromocao = hoje.AddDays(s.OffsetFim)
                }, dono.Id);

                if (add.Success)
                {
                    var estoqueId = add.Data!.Id;
                    await estoqueSvc.AtualizarEstoqueAsync(estoqueId, new UpdateEstoqueRequest
                    {
                        QuantidadeEstoque = s.NovaQtd,
                        AlertaEstoqueMinimo = s.NovoAlerta,
                        PrecoVenda = s.NovoPreco
                    }, dono.Id);
                }

                // Invariantes globais no estado persistido após qualquer sequência de mutações
                var itens = await banco.EstoqueLojas.AsNoTracking().ToListAsync();
                foreach (var it in itens)
                {
                    Assert.True(it.QuantidadeEstoque >= 0);
                    Assert.True(it.AlertaEstoqueMinimo >= 0);
                    Assert.True(it.PrecoVenda > 0m);
                    if (it.EmPromocao)
                    {
                        Assert.True(it.PrecoPromocional.HasValue && it.PrecoPromocional.Value > 0m);
                        Assert.True(it.PrecoPromocional.Value < it.PrecoVenda);
                        if (it.DataInicioPromocao.HasValue && it.DataFimPromocao.HasValue)
                            Assert.True(it.DataInicioPromocao.Value <= it.DataFimPromocao.Value);
                    }
                    else
                    {
                        Assert.Null(it.PrecoPromocional);
                    }
                }

                var dash = await lojaSvc.ObterDashboardLojistaAsync(loja.Id, dono.Id);
                Assert.True(dash.Success);
                var reaisAtivas = itens.Count(i => i.PromocaoAtivaEm(hoje));
                Assert.Equal(reaisAtivas, dash.Data!.TotalOfertasAtivas);
            },
            iterations: 35);
    }

    [Fact]
    public async Task Seguranca_AntiIdorGaragemAutoAvaliacaoECnpjDuplicadoComMascaraDiferente()
    {
        await PropCheck.ForAllAsync(
            "Anti-IDOR + Auto-avaliacao + CNPJ normalizado (issue #26 / bb6c92d)",
            gen => gen.ValidCnpj(formatted: true),
            async cnpjFormatado =>
            {
                await using var banco = BancoEmMemoria.Criar();
                var dono = new Usuario { Nome = "Dono", Email = $"d_{Guid.NewGuid():N}@test.com", SenhaHash = "x", TipoUsuario = TipoUsuario.LOJISTA };
                var outro = new Usuario { Nome = "Outro", Email = $"o_{Guid.NewGuid():N}@test.com", SenhaHash = "x", TipoUsuario = TipoUsuario.LOJISTA };
                var modelo = new ModeloMoto { Marca = "Yamaha", Modelo = "Fazer 250", AnoInicio = 2018, AnoFim = 2025 };
                banco.Usuarios.AddRange(dono, outro);
                banco.ModelosMoto.Add(modelo);
                await banco.SaveChangesAsync();

                var motoPrivada = new GaragemVirtual { UsuarioId = dono.Id, ModeloMotoId = modelo.Id, AnoFabricacao = 2022, Apelido = "Segredo" };
                banco.GaragemVirtual.Add(motoPrivada);
                await banco.SaveChangesAsync();

                var lojaSvc = new LojaService(banco, _geo, new Mock<INominatimGeocodingService>().Object);
                var buscaSvc = new BuscaRecomendacaoService(banco, _geo, new CompatibilidadeService(banco));
                var avalSvc = new AvaliacaoService(banco);

                // 1. Anti-IDOR em GaragemVirtualId: terceiro não recebe descrição nem filtro da moto de outro usuário
                var buscaInvasor = await buscaSvc.BuscarOfertasAsync(
                    new BuscaFiltrosRequest { GaragemVirtualId = motoPrivada.Id },
                    solicitanteUsuarioId: outro.Id);
                Assert.True(buscaInvasor.Success);
                Assert.Null(buscaInvasor.Data!.MotoFiltroDescricao);
                Assert.False(buscaInvasor.Data.FiltroCompatibilidadeAtivo);

                // 2. CNPJ duplicado com máscara diferente (formatado vs só dígitos) é rejeitado
                var cnpjDigitos = SegurancaValidacao.ApenasDigitos(cnpjFormatado);
                var loja1 = await lojaSvc.CriarLojaAsync(dono.Id, new CreateLojaRequest
                {
                    NomeFantasia = "Loja A",
                    Cnpj = cnpjFormatado,
                    EnderecoCompleto = "Rua A, 10",
                    Latitude = -10.9m,
                    Longitude = -37.0m
                });
                Assert.True(loja1.Success, loja1.Message);

                var loja2 = await lojaSvc.CriarLojaAsync(outro.Id, new CreateLojaRequest
                {
                    NomeFantasia = "Loja B",
                    Cnpj = cnpjDigitos,
                    EnderecoCompleto = "Rua B, 20",
                    Latitude = -10.9m,
                    Longitude = -37.0m
                });
                Assert.False(loja2.Success);

                // 3. Auto-avaliação bloqueada para o dono da loja
                var autoAval = await avalSvc.AvaliarLojaAsync(dono.Id, loja1.Data!.Id, new CriarAvaliacaoRequest { Nota = 5, Recomenda = true });
                Assert.False(autoAval.Success);
            },
            iterations: 15);
    }
}
