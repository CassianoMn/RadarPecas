using Microsoft.EntityFrameworkCore;
using Microsoft.Extensions.Logging;
using RadarPecas.Domain.Entities;
using RadarPecas.Domain.Enums;

namespace RadarPecas.Infrastructure.Data;

public static class DatabaseSeeder
{
    private sealed record PecaSeed(string Sku, string Ean, string Nome, string Categoria, string Descricao, string Foto, string Specs);

    private sealed record LojaSeed(
        string LojaId, string UsuarioId, string LojistaNome, string LojistaEmail, string NomeFantasia, string Cnpj,
        string Endereco, decimal Lat, decimal Lon, string Telefone, string Email, string Horarios,
        string FotoPerfil, string GaleriaFoto, decimal Multiplicador, string[] PromoSkus, int Nota, string Comentario);

    private static readonly Dictionary<string, (decimal Lat, decimal Lon)> CoordenadasAntigasDoSeed = new()
    {
        ["09.345.120/0001-38"] = (-10.91180000m, -37.07250000m),
        ["16.789.231/0001-99"] = (-10.91140000m, -37.07180000m),
        ["05.823.114/0001-45"] = (-10.69595000m, -37.42788000m),
        ["14.238.901/0001-82"] = (-10.69720000m, -37.42704000m),
        ["08.451.239/0001-63"] = (-10.68197000m, -37.41855000m),
        ["13.912.445/0001-20"] = (-10.68445000m, -37.42433000m),
        ["22.115.890/0001-33"] = (-10.68350000m, -37.42050000m),
        ["19.340.582/0001-77"] = (-10.68650000m, -37.42620000m),
        ["15.670.392/0001-88"] = (-10.53980000m, -37.42250000m),
        ["31.420.781/0001-05"] = (-10.53880000m, -37.42100000m),
        ["28.514.890/0001-94"] = (-10.57545000m, -37.34052000m),
        ["33.621.198/0001-41"] = (-10.57720000m, -37.34180000m),
        ["35.120.932/0001-22"] = (-10.73800000m, -37.49250000m),
        ["18.239.012/0001-56"] = (-10.91403000m, -37.67514000m)
    };

    private static readonly (string Marca, string Modelo, int? AnoInicio, int? AnoFim)[] ModelosCatalogo =
    [
        ("Honda", "CG 125", 1976, 2018), ("Honda", "CG 150 Titan", 2004, 2015), ("Honda", "CG 150 Fan", 2009, 2015),
        ("Honda", "CG 160 Titan", 2016, null), ("Honda", "CG 160 Fan", 2016, null), ("Honda", "NXR 150 Bros", 2003, 2015),
        ("Honda", "NXR 160 Bros", 2015, null), ("Honda", "CB 250F Twister", 2016, 2022), ("Honda", "CB 300F Twister", 2023, null),
        ("Honda", "CB 500F", 2014, null), ("Honda", "CB 650R", 2020, null), ("Honda", "XRE 190", 2016, null),
        ("Honda", "XRE 300", 2010, 2023), ("Honda", "Sahara 300", 2024, null), ("Honda", "Biz 100", 1998, 2015),
        ("Honda", "Biz 110i", 2016, 2024), ("Honda", "Biz 125", 2005, null), ("Honda", "Pop 100", 2007, 2015),
        ("Honda", "Pop 110i", 2016, null), ("Honda", "PCX 150", 2014, 2022), ("Honda", "PCX 160", 2022, null),
        ("Honda", "ADV 150", 2021, null),
        ("Yamaha", "YBR 125", 2000, 2008), ("Yamaha", "Factor 125i", 2017, null), ("Yamaha", "Factor 150", 2016, null),
        ("Yamaha", "Fazer 150", 2014, null), ("Yamaha", "Fazer FZ15", 2023, null), ("Yamaha", "Fazer FZ25", 2018, null),
        ("Yamaha", "Crosser 150", 2015, null), ("Yamaha", "Lander 250", 2007, null), ("Yamaha", "Ténéré 250", 2011, 2019),
        ("Yamaha", "NMAX 160", 2016, null), ("Yamaha", "Fluo 125", 2022, null), ("Yamaha", "Neo 125", 2017, null),
        ("Yamaha", "MT-03", 2016, null), ("Yamaha", "MT-07", 2015, null), ("Yamaha", "YZF-R3", 2016, null),
        ("Suzuki", "Intruder 125", 2002, 2016), ("Suzuki", "Yes 125", 2005, 2016), ("Suzuki", "Burgman 125", 2005, 2019),
        ("Suzuki", "GSX-S750", 2018, null), ("Suzuki", "V-Strom 650", 2012, null),
        ("Kawasaki", "Ninja 300", 2013, 2018), ("Kawasaki", "Ninja 400", 2019, null), ("Kawasaki", "Z400", 2020, null),
        ("Kawasaki", "Versys-X 300", 2018, null), ("Kawasaki", "Z650", 2018, null),
        ("Shineray", "XY 50", 2010, null), ("Shineray", "Jet 50", 2013, null), ("Shineray", "Jet 125", 2018, null),
        ("Shineray", "Worker 125", 2021, null), ("Shineray", "SHI 175", 2023, null),
        ("Haojue", "DK 150", 2018, null), ("Haojue", "DK 160", 2022, null), ("Haojue", "DR 160", 2020, null),
        ("Haojue", "Chopper Road 150", 2018, null), ("Haojue", "NK 150", 2022, null), ("Haojue", "Master Ride 150", 2022, null),
        ("Dafra", "Apache RTR 200", 2019, null), ("Dafra", "NH 190", 2020, null), ("Dafra", "Citycom 300i", 2011, null),
        ("Dafra", "Cruisym 150", 2021, null),
        ("Royal Enfield", "Classic 350", 2022, null), ("Royal Enfield", "Meteor 350", 2021, null),
        ("Royal Enfield", "Hunter 350", 2023, null), ("Royal Enfield", "Himalayan 411", 2019, null),
        ("Royal Enfield", "Interceptor 650", 2020, null),
        ("BMW", "G 310 R", 2017, null), ("BMW", "G 310 GS", 2018, null), ("BMW", "F 750 GS", 2019, null),
        ("BMW", "F 850 GS", 2019, null), ("BMW", "R 1250 GS", 2019, null),
        ("Triumph", "Tiger 660", 2022, null), ("Triumph", "Tiger 900", 2020, null), ("Triumph", "Street Triple 765", 2018, null),
        ("Triumph", "Speed 400", 2024, null), ("Triumph", "Scrambler 400 X", 2024, null),
        ("Bajaj", "Dominar 160", 2022, null), ("Bajaj", "Dominar 200", 2022, null), ("Bajaj", "Dominar 400", 2022, null),
        ("Ducati", "Monster", 2010, null), ("Ducati", "Scrambler", 2015, null), ("Ducati", "Multistrada", 2012, null)
    ];

    private static readonly PecaSeed[] PecasCatalogo =
    [
        new("VELA-NGK-CPR8EA9", "7897707504268", "Vela de Ignição NGK CPR8EA-9", "Ignição",
            "Vela de ignição padrão resistiva NGK para motores monocilíndricos.", "/seed/vela-ignicao.webp",
            "{\"grau_termico\": \"8\", \"rosca\": \"10mm\", \"eletrodo\": \"Níquel\"}"),
        new("PAST-COBREQ-N917", "7892679091702", "Pastilha de Freio Dianteira Cobreq Street N-917", "Freios",
            "Pastilha orgânica para disco dianteiro, alta durabilidade e frenagem precisa.", "/seed/pastilha-freio.webp",
            "{\"posicao\": \"Dianteira\", \"material\": \"Orgânica\", \"linha\": \"Street\"}"),
        new("FILT-OLEO-FRAM-CH6015", "7896489311024", "Filtro de Óleo Fram CH6015", "Filtros",
            "Filtro de óleo de alta retenção de impurezas para proteção do motor.", "/seed/filtro-oleo.webp",
            "{\"tipo\": \"Refil interno\", \"meio_filtrante\": \"Celulose microfibra\"}"),
        new("KIT-VAZ-CG160-RET", "7891234567890", "Kit Relação Transmissão Vaz com Retentor Aço 1045", "Transmissão",
            "Kit completo de transmissão (coroa, pinhão e corrente com o-ring retentor).", "/seed/kit-relacao.webp",
            "{\"coroa\": \"44D\", \"pinhao\": \"15D\", \"corrente\": \"428HO-118L com retentor\", \"aco\": \"1045\"}"),
        new("PNEU-PIRELLI-CITY-9090", "7898523697412", "Pneu Traseiro Pirelli City Dragon 90/90-18 57P TT", "Pneus",
            "Pneu para uso urbano com excelente rendimento quilométrico e aderência no molhado.", "/seed/pneu-traseiro.webp",
            "{\"medida\": \"90/90-18\", \"posicao\": \"Traseiro\", \"indice_carga\": \"57 (230 kg)\", \"indice_vel\": \"P (150 km/h)\"}"),
        new("BAT-HELIAR-HTZ6L", "7891472583690", "Bateria Selada Heliar 12V 5Ah HTZ6L AGM", "Elétrica",
            "Bateria livre de manutenção com tecnologia AGM e alta corrente de partida.", "/seed/bateria-moto.webp",
            "{\"tensao\": \"12V\", \"capacidade\": \"5Ah\", \"cca\": \"50A\", \"tecnologia\": \"AGM / VRLA\"}"),
        new("OLEO-MOBIL-10W30-4T", "7896541230987", "Óleo de Motor Mobil Super Moto 4T 10W-30 Semissintético 1L", "Lubrificantes",
            "Lubrificante semissintético de alta performance atendendo API SL e JASO MA2.", "/seed/oleo-mobil-4t.webp",
            "{\"viscosidade\": \"10W-30\", \"base\": \"Semissintético\", \"normas\": \"API SL / JASO MA2\", \"volume\": \"1 Litro\"}"),
        new("LAMP-LED-PHILIPS-H4", "7894561237895", "Lâmpada de Farol H4 LED Philips Ultinon Moto 6000K", "Iluminação",
            "Lâmpada LED automotiva de feixe concentrado sem ofuscamento e luz branca pura.", "/seed/lampada-led-h4.webp",
            "{\"encaixe\": \"H4\", \"temperatura_cor\": \"6000K\", \"potencia\": \"12W\", \"durabilidade\": \"1500h\"}"),
        new("CABO-EMB-MOTOBOR-CG160", "7893214569871", "Cabo de Embreagem Reforçado Motobor CG 160", "Cabos & Comandos",
            "Cabo de embreagem com teflon interno de acionamento ultra macio e resistente.", "/seed/cabo-embreagem.webp",
            "{\"revestimento\": \"Teflon\", \"comprimento\": \"105cm\", \"garantia\": \"6 meses\"}"),
        new("CORREIA-GATES-NMAX", "7896547893215", "Correia de Transmissão CVT Gates Powerlink NMAX 160", "Transmissão",
            "Correia dentada de alta durabilidade e dissipação térmica para scooter.", "/seed/correia-cvt.webp",
            "{\"material\": \"EPDM com cordonéis de aramida\", \"perfil\": \"CVT\", \"scooter\": \"NMAX 160\"}")
    ];

    private static readonly (string Sku, string[] Modelos)[] CompatibilidadesPadrao =
    [
        ("VELA-NGK-CPR8EA9", ["CG 160 Titan", "CG 160 Fan", "NXR 160 Bros", "Factor 150"]),
        ("PAST-COBREQ-N917", ["CG 160 Titan", "CG 160 Fan", "CB 300F Twister", "Fazer FZ25"]),
        ("FILT-OLEO-FRAM-CH6015", ["Fazer FZ25", "CB 300F Twister"]),
        ("KIT-VAZ-CG160-RET", ["CG 160 Titan", "CG 160 Fan"]),
        ("PNEU-PIRELLI-CITY-9090", ["CG 160 Titan", "CG 160 Fan", "Factor 150"]),
        ("BAT-HELIAR-HTZ6L", ["CG 160 Titan", "CG 160 Fan", "NXR 160 Bros", "Factor 150"]),
        ("OLEO-MOBIL-10W30-4T", ["CG 160 Titan", "CG 160 Fan", "NXR 160 Bros", "CB 300F Twister"]),
        ("LAMP-LED-PHILIPS-H4", ["CG 160 Titan", "CG 160 Fan", "Fazer FZ25", "Factor 150"]),
        ("CABO-EMB-MOTOBOR-CG160", ["CG 160 Titan", "CG 160 Fan"]),
        ("CORREIA-GATES-NMAX", ["NMAX 160"])
    ];

    private const string Img1 = "https://images.unsplash.com/photo-1558981403-c5f9899a28bc?w=600";
    private const string Img2 = "https://images.unsplash.com/photo-1558981359-219d6364c9c8?w=600";
    private const string Img3 = "https://images.unsplash.com/photo-1619642751034-765dfdf7c58e?w=600";
    private const string Img4 = "https://images.unsplash.com/photo-1580828343064-fde4fc206bc6?w=600";
    private const string Img5 = "https://images.unsplash.com/photo-1568772585407-9361f9bf3a87?w=600";
    private const string Img6 = "https://images.unsplash.com/photo-1558980394-4c7c9299fe96?w=600";

    private static readonly LojaSeed[] LojasCatalogo =
    [
        new("3c262f1f-fc16-4f8c-b78c-dc8b2e414327", "334e7d2b-26a3-4d29-b048-807ac9e0b646", "Carlos Alberto (Lojista)", "lojista@gmail.com",
            "Radar Motos & Peças Central", "12.345.678/0001-90", "Av. Barão de Maruim, 500 - Centro, Aracaju - SE", -10.91841000m, -37.04928000m,
            "(79) 99988-7766", "contato@radarmotosaracaju.com.br", "{\"seg_sex\": \"08:00 - 18:00\", \"sab\": \"08:00 - 13:00\"}", Img1, Img2, 1.00m,
            ["VELA-NGK-CPR8EA9", "OLEO-MOBIL-10W30-4T"], 5, "Excelente loja! Atendimento rápido e grande estoque de peças originais."),
        new("803b36f8-a433-4f85-ba75-0cfc13534110", "5dfadb41-6ebd-41c2-86f0-803991b5379a", "Mariana Costa (Lojista)", "mariana@gmail.com",
            "MotoPower Peças & Oficina", "98.765.432/0001-10", "Rua Mariano Salmeron, 250 - Siqueira Campos, Aracaju - SE", -10.91097000m, -37.07108000m,
            "(79) 98877-6655", "vendas@motopower.com.br", "{\"seg_sex\": \"07:30 - 18:00\", \"sab\": \"08:00 - 12:00\"}", Img3, Img4, 0.95m,
            ["PAST-COBREQ-N917", "KIT-VAZ-CG160-RET"], 4, "Ótimos preços e mecânicos capacitados. Recomendo."),
        new("a1111111-1111-4111-8111-111111111103", "b1111111-1111-4111-8111-111111111103", "Jorge Cavalcante (Lojista)", "jorge@jcmotos.com.br",
            "J&C Motos e Peças", "09.345.120/0001-38", "Rua Mariano Salmeron, 535 - Siqueira Campos, Aracaju - SE", -10.91096000m, -37.07240000m,
            "(79) 3241-8383", "jcmotos@jcmotos.com.br", "{\"seg_sex\": \"08:00 - 18:00\", \"sab\": \"08:00 - 12:30\"}", Img1, Img2, 0.98m,
            ["PNEU-PIRELLI-CITY-9090", "BAT-HELIAR-HTZ6L"], 5, "Grande variedade de peças no Siqueira Campos, encontrei tudo de primeira."),
        new("a1111111-1111-4111-8111-111111111104", "b1111111-1111-4111-8111-111111111104", "Gilvan Matos (Lojista)", "gilvan@ciclomotosaju.com.br",
            "Ciclo Motos Peças", "16.789.231/0001-99", "Rua Mariano Salmeron, 483 - Siqueira Campos, Aracaju - SE", -10.91096500m, -37.07185000m,
            "(79) 3241-7243", "contato@ciclomotosaju.com.br", "{\"seg_sex\": \"07:30 - 18:00\", \"sab\": \"08:00 - 13:00\"}", Img5, Img3, 0.96m,
            ["FILT-OLEO-FRAM-CH6015", "LAMP-LED-PHILIPS-H4"], 4, "Atendimento muito atencioso e preço justo em motopeças."),
        new("a1111111-1111-4111-8111-111111111105", "b1111111-1111-4111-8111-111111111105", "Everton Lima (Lojista)", "everton@itabaianamotos.com.br",
            "Itabaiana Motos Honda", "05.823.114/0001-45", "Av. Dr. Luiz Magalhães, 1597 - Marianga, Itabaiana - SE", -10.70068980m, -37.42855630m,
            "(79) 3421-2000", "contato@itabaianamotos.com.br", "{\"seg_sex\": \"07:30 - 18:00\", \"sab\": \"08:00 - 12:30\"}", Img1, Img2, 1.05m,
            ["VELA-NGK-CPR8EA9", "PAST-COBREQ-N917"], 5, "Concessionária nota 10! Peças genuínas Honda e oficina impecável."),
        new("a1111111-1111-4111-8111-111111111106", "b1111111-1111-4111-8111-111111111106", "Halley Santos (Lojista)", "halley@halleymotopecas.com.br",
            "Halley Moto Peças", "14.238.901/0001-82", "Av. 28 de Agosto, 1724 - Marianga, Itabaiana - SE", -10.69711700m, -37.42704250m,
            "(79) 3431-1933", "halley@halleymotopecas.com.br", "{\"seg_sex\": \"07:30 - 18:00\", \"sab\": \"07:30 - 13:00\"}", Img5, Img4, 0.94m,
            ["KIT-VAZ-CG160-RET", "PNEU-PIRELLI-CITY-9090"], 5, "Tradição em Itabaiana! Grande estoque, preço excelente e serviço de retífica confiável."),
        new("a1111111-1111-4111-8111-111111111107", "b1111111-1111-4111-8111-111111111107", "Osias Mendonça (Lojista)", "osias@osiasmotopecas.com.br",
            "Osias Moto Peças", "08.451.239/0001-63", "Rua Percílio Andrade, 2021 - Bananeiras, Itabaiana - SE", -10.68184440m, -37.41908580m,
            "(79) 3431-1852", "osias@osiasmotopecas.com.br", "{\"seg_sex\": \"08:00 - 18:00\", \"sab\": \"08:00 - 13:00\"}", Img6, Img3, 0.93m,
            ["BAT-HELIAR-HTZ6L", "OLEO-MOBIL-10W30-4T"], 5, "Melhor preço de baterias e lubrificantes da cidade, recomendo demais."),
        new("a1111111-1111-4111-8111-111111111108", "b1111111-1111-4111-8111-111111111108", "Marcos Joya (Lojista)", "marcos@joyamotopecas.com.br",
            "Joya Moto Peças", "13.912.445/0001-20", "Rua Marechal Deodoro da Fonseca, 711 - Mamede Paes Mendonça, Itabaiana - SE", -10.68125000m, -37.42375000m,
            "(79) 99873-3737", "vendas@joyamotopecas.com.br", "{\"seg_sex\": \"07:30 - 17:30\", \"sab\": \"07:30 - 12:00\"}", Img3, Img1, 0.92m,
            ["FILT-OLEO-FRAM-CH6015", "CABO-EMB-MOTOBOR-CG160"], 4, "Distribuição forte com ótimo preço tanto no atacado quanto no varejo."),
        new("a1111111-1111-4111-8111-111111111109", "b1111111-1111-4111-8111-111111111109", "Rafael Luz (Lojista)", "rafael@rafaelluzmotopecas.com.br",
            "Motopeças Rafael Luz", "22.115.890/0001-33", "Rua Percílio Andrade, 1898 - Centro, Itabaiana - SE", -10.68201000m, -37.42095000m,
            "(79) 99984-4950", "rafael@rafaelluzmotopecas.com.br", "{\"seg_sex\": \"08:00 - 18:00\", \"sab\": \"08:00 - 12:00\"}", Img4, Img5, 0.95m,
            ["LAMP-LED-PHILIPS-H4", "CORREIA-GATES-NMAX"], 5, "Atendimento prestativo e honesto. Troca de peças rápida no centro de Itabaiana."),
        new("a1111111-1111-4111-8111-111111111110", "b1111111-1111-4111-8111-111111111110", "Luís Fernando (Lojista)", "luis@luismotopecas.com.br",
            "Luís Moto Peças", "19.340.582/0001-77", "Rua José Paulo Santana, 636 - Centro, Itabaiana - SE", -10.68219000m, -37.43728000m,
            "(79) 99912-3489", "luismotopecas@gmail.com", "{\"seg_sex\": \"07:30 - 18:00\", \"sab\": \"07:30 - 13:00\"}", Img2, Img6, 0.95m,
            ["VELA-NGK-CPR8EA9", "KIT-VAZ-CG160-RET"], 4, "Sempre tem peças de reposição rápida para CG e Fan com preço justo."),
        new("a1111111-1111-4111-8111-111111111111", "b1111111-1111-4111-8111-111111111111", "Marcelo Santos (Lojista)", "marcelo@marcelomotopecas.com.br",
            "Marcelo Moto Peças", "27.810.450/0001-12", "Rua Nova Brasília, s/n - Centro, Malhador - SE", -10.66230000m, -37.30889000m,
            "(79) 99646-8837", "marcelo@marcelomotopecas.com.br", "{\"seg_sex\": \"07:30 - 17:30\", \"sab\": \"07:30 - 12:00\"}", Img1, Img3, 0.98m,
            ["PAST-COBREQ-N917", "OLEO-MOBIL-10W30-4T"], 5, "Referência em motopeças em Malhador! Salvou meu dia com uma relação pronta entrega."),
        new("a1111111-1111-4111-8111-111111111112", "b1111111-1111-4111-8111-111111111112", "Tadeu Teixeira (Lojista)", "tadeu@tadeumotopecas.com.br",
            "Tadeu Moto Peças", "15.670.392/0001-88", "Av. Dr. Carlos Firpo, 28 - Centro, Ribeirópolis - SE", -10.53726820m, -37.43486370m,
            "(79) 99943-5063", "tadeu@tadeumotopecas.com.br", "{\"seg_sex\": \"07:30 - 17:30\", \"sab\": \"07:30 - 12:00\"}", Img5, Img2, 0.97m,
            ["VELA-NGK-CPR8EA9", "BAT-HELIAR-HTZ6L"], 5, "Tadeu é muito gente boa, atendimento prestativo e ótimo estoque em Ribeirópolis."),
        new("a1111111-1111-4111-8111-111111111113", "b1111111-1111-4111-8111-111111111113", "Marcos Souza (Lojista)", "marcos@marcossouzamotos.com.br",
            "Motopeças Marcos Souza", "31.420.781/0001-05", "Avenida da Paz, 95 - Centro, Ribeirópolis - SE", -10.53523500m, -37.43603400m,
            "(79) 99662-8115", "marcos@marcossouzamotos.com.br", "{\"seg_sex\": \"08:00 - 18:00\", \"sab\": \"08:00 - 12:00\"}", Img3, Img4, 0.96m,
            ["KIT-VAZ-CG160-RET", "OLEO-MOBIL-10W30-4T"], 4, "Boa oficina mecânica e motopeças variadas."),
        new("a1111111-1111-4111-8111-111111111114", "b1111111-1111-4111-8111-111111111114", "Yuri Santana (Lojista)", "yuri@yurimotopecas.com.br",
            "Yuri Moto Peças", "28.514.890/0001-94", "Rua Nossa Senhora de Lourdes, s/n - Centro, Moita Bonita - SE", -10.57818300m, -37.34087900m,
            "(79) 99890-6318", "yuri@yurimotopecas.com.br", "{\"seg_sex\": \"07:30 - 17:30\", \"sab\": \"07:30 - 12:00\"}", Img6, Img1, 0.98m,
            ["FILT-OLEO-FRAM-CH6015", "PNEU-PIRELLI-CITY-9090"], 5, "Excelente loja em Moita Bonita! Peças novas com garantia."),
        new("a1111111-1111-4111-8111-111111111115", "b1111111-1111-4111-8111-111111111115", "José Carlos Nenê (Lojista)", "nene@nenemotopecas.com.br",
            "Nenê Moto Peças", "33.621.198/0001-41", "Rua Ernesto Geisel, 190 - Centro, Moita Bonita - SE", -10.57958390m, -37.34038570m,
            "(79) 99812-7744", "nene@nenemotopecas.com.br", "{\"seg_sex\": \"08:00 - 18:00\", \"sab\": \"08:00 - 12:30\"}", Img4, Img5, 0.97m,
            ["PAST-COBREQ-N917", "LAMP-LED-PHILIPS-H4"], 4, "Atendimento cordial e serviços rápidos em motos na Moita."),
        new("a1111111-1111-4111-8111-111111111116", "b1111111-1111-4111-8111-111111111116", "Claudemir Britense (Lojista)", "britense@britensemotopecas.com.br",
            "Moto Peças Britense", "07.214.568/0001-70", "Rodovia João Paulo II, 117 - Centro, Campo do Brito - SE", -10.73334000m, -37.48706000m,
            "(79) 99905-0830", "britense@britensemotopecas.com.br", "{\"seg_sex\": \"07:30 - 18:00\", \"sab\": \"07:30 - 12:30\"}", Img1, Img3, 0.96m,
            ["KIT-VAZ-CG160-RET", "BAT-HELIAR-HTZ6L"], 5, "Loja tradicional em Campo do Brito na rodovia. Fácil acesso e ótimo estoque."),
        new("a1111111-1111-4111-8111-111111111117", "b1111111-1111-4111-8111-111111111117", "Victor Santos (Lojista)", "victor@victorsantosmotos.com.br",
            "Oficina & Peças Victor Santos", "35.120.932/0001-22", "Rua Pedro Francisco de Jesus, 372 - Centro, Campo do Brito - SE", -10.75498330m, -37.49093400m,
            "(79) 99999-0053", "victor@victorsantosmotos.com.br", "{\"seg_sex\": \"08:00 - 18:00\", \"sab\": \"08:00 - 13:00\"}", Img5, Img4, 0.95m,
            ["VELA-NGK-CPR8EA9", "CABO-EMB-MOTOBOR-CG160"], 4, "Mecânico de muita confiança e peças de qualidade."),
        new("a1111111-1111-4111-8111-111111111118", "b1111111-1111-4111-8111-111111111118", "Geraldo Andrade (Lojista)", "geraldo@geralmotopecas.com.br",
            "Geral Moto Peças", "04.912.834/0001-65", "Rua Quintino Bocaiúva, 34 - Centro, Lagarto - SE", -10.91815000m, -37.67019000m,
            "(79) 3631-2943", "contato@geralmotopecas.com.br", "{\"seg_sex\": \"07:30 - 18:00\", \"sab\": \"08:00 - 12:00\"}", Img3, Img1, 0.96m,
            ["PAST-COBREQ-N917", "PNEU-PIRELLI-CITY-9090"], 5, "Uma das maiores de Lagarto. Peças originais e paralelas com ótimo custo-benefício."),
        new("a1111111-1111-4111-8111-111111111119", "b1111111-1111-4111-8111-111111111119", "José Neto (Lojista)", "neto@netomotos.com.br",
            "Neto Motos", "18.239.012/0001-56", "Avenida Contorno, 3111 - Novo Horizonte, Lagarto - SE", -10.91093130m, -37.67226110m,
            "(79) 99961-1077", "neto@netomotos.com.br", "{\"seg_sex\": \"07:30 - 18:00\", \"sab\": \"07:30 - 12:30\"}", Img6, Img2, 0.97m,
            ["KIT-VAZ-CG160-RET", "OLEO-MOBIL-10W30-4T"], 5, "Excelente atendimento na Av. Contorno, preço honesto e rapidez."),
        new("a1111111-1111-4111-8111-111111111120", "b1111111-1111-4111-8111-111111111120", "Márcio Pimentinha (Lojista)", "marcio@pimentinhamotopecas.com.br",
            "Pimentinha Moto Peças", "21.670.432/0001-83", "Rua Filadelfo Dórea, 278 - Centro, Lagarto - SE", -10.91451000m, -37.66375000m,
            "(79) 99869-6786", "pimentinha@pimentinhamotopecas.com.br", "{\"seg_sex\": \"08:00 - 18:00\", \"sab\": \"08:00 - 13:00\"}", Img4, Img5, 0.94m,
            ["VELA-NGK-CPR8EA9", "BAT-HELIAR-HTZ6L"], 4, "Pimentinha sempre acha a peça certa pra você, muito gente boa.")
    ];

    private static readonly string[] HostsLegados =
    [
        "http2.mlstatic.com", "karhub-images.karhub.com.br", "fortnine.ca",
        "tyre-images.pirelli.com", "cdn.awsli.com.br", "fortbras.vteximg.com.br", "images.unsplash.com"
    ];

    public static async Task SeedAsync(RadarPecasDbContext context, ILogger logger)
    {
        try
        {
            var modelosPorChave = await SeedModelosAsync(context, logger);
            var todasPecas = await SeedPecasAsync(context, logger);
            await SeedCompatibilidadesAsync(context, logger, modelosPorChave, todasPecas);
            var motociclista = await SeedMotociclistaAsync(context, logger, modelosPorChave);
            await SeedLojasEEstoqueAsync(context, todasPecas, motociclista);
            await CorrigirImagensLegadasAsync(context);

            logger.LogInformation("Seed de dados concluído com sucesso: 20 lojas de Sergipe ativas!");
        }
        catch (Exception ex)
        {
            logger.LogError(ex, "Erro ao executar o seed do banco de dados.");
        }
    }

    private static async Task<Dictionary<(string Marca, string Modelo), ModeloMoto>> SeedModelosAsync(RadarPecasDbContext context, ILogger logger)
    {
        Dictionary<(string Marca, string Modelo), ModeloMoto> existentesPorChave = [];
        await context.ExecuteWithModeloMotoWriteLockAsync(async token =>
        {
            var existentes = await context.ModelosMoto.OrderBy(m => m.Id).ToListAsync(token);
            foreach (var m in existentes)
                existentesPorChave.TryAdd((m.Marca.Trim().ToUpperInvariant(), m.Modelo.Trim().ToUpperInvariant()), m);

            var novos = new List<ModeloMoto>();
            var atualizou = false;
            foreach (var item in ModelosCatalogo)
            {
                var chave = (item.Marca.ToUpperInvariant(), item.Modelo.ToUpperInvariant());
                if (existentesPorChave.TryGetValue(chave, out var existente))
                {
                    if (item.AnoFim == null && existente.AnoFim == 2026)
                    {
                        if ((item.Marca, item.Modelo, existente.AnoInicio) is ("Honda", "Biz 125", 2011) or ("Yamaha", "Lander 250", 2019))
                            existente.AnoInicio = item.AnoInicio;
                        existente.AnoFim = null;
                        atualizou = true;
                    }
                    continue;
                }

                var novo = new ModeloMoto { Marca = item.Marca, Modelo = item.Modelo, AnoInicio = item.AnoInicio, AnoFim = item.AnoFim };
                novos.Add(novo);
                existentesPorChave[chave] = novo;
            }

            if (novos.Count > 0 || atualizou)
            {
                if (novos.Count > 0) await context.ModelosMoto.AddRangeAsync(novos, token);
                await context.SaveChangesAsync(token);
                logger.LogInformation("Seed incremental de modelos concluído ({Novos} adicionados).", novos.Count);
            }
        });
        return existentesPorChave;
    }

    private static async Task<List<Peca>> SeedPecasAsync(RadarPecasDbContext context, ILogger logger)
    {
        if (!await context.Pecas.AnyAsync())
        {
            var pecas = PecasCatalogo.Select(p => new Peca
            {
                Sku = p.Sku, CodigoEan = p.Ean, Nome = p.Nome, Categoria = p.Categoria,
                Descricao = p.Descricao, FotoPecaUrl = p.Foto, Especificacoes = p.Specs
            }).ToList();

            await context.Pecas.AddRangeAsync(pecas);
            await context.SaveChangesAsync();
            logger.LogInformation("Peças cadastradas com sucesso.");
            return pecas;
        }
        return await context.Pecas.OrderBy(p => p.Id).ToListAsync();
    }

    private static async Task SeedCompatibilidadesAsync(
        RadarPecasDbContext context,
        ILogger logger,
        Dictionary<(string Marca, string Modelo), ModeloMoto> modelosPorChave,
        List<Peca> todasPecas)
    {
        if (await context.CompatibilidadesPecaMoto.AnyAsync()) return;

        var pecasPorSku = todasPecas.Where(p => p.Sku != null).ToDictionary(p => p.Sku!, StringComparer.OrdinalIgnoreCase);
        var modelosPorNome = modelosPorChave.Values
            .GroupBy(m => m.Modelo, StringComparer.OrdinalIgnoreCase)
            .ToDictionary(g => g.Key, g => g.First(), StringComparer.OrdinalIgnoreCase);

        var compatibilidades = new List<CompatibilidadePecaMoto>();
        foreach (var (sku, nomesModelos) in CompatibilidadesPadrao)
        {
            if (!pecasPorSku.TryGetValue(sku, out var peca)) continue;
            foreach (var nomeModelo in nomesModelos)
            {
                if (modelosPorNome.TryGetValue(nomeModelo, out var modelo))
                    compatibilidades.Add(new CompatibilidadePecaMoto { PecaId = peca.Id, ModeloMotoId = modelo.Id });
            }
        }

        if (compatibilidades.Count > 0)
        {
            await context.CompatibilidadesPecaMoto.AddRangeAsync(compatibilidades);
            await context.SaveChangesAsync();
            logger.LogInformation("Compatibilidades cadastradas com sucesso.");
        }
    }

    private static async Task<Usuario> SeedMotociclistaAsync(
        RadarPecasDbContext context,
        ILogger logger,
        Dictionary<(string Marca, string Modelo), ModeloMoto> modelosPorChave)
    {
        var motociclista = await context.Usuarios.FirstOrDefaultAsync(u => u.Email == "motociclista@radarpecas.com.br");
        if (motociclista != null) return motociclista;

        motociclista = new Usuario
        {
            Id = Guid.Parse("cf8828f2-1aa1-4534-844b-1899e5803a8c"),
            Nome = "Lucas Oliveira (Motociclista)",
            Email = "motociclista@radarpecas.com.br",
            SenhaHash = BCrypt.Net.BCrypt.HashPassword("Moto#2026", 11),
            TipoUsuario = TipoUsuario.MOTOCICLISTA,
            DataCadastro = DateTime.UtcNow
        };
        await context.Usuarios.AddAsync(motociclista);

        if (modelosPorChave.TryGetValue(("HONDA", "CG 160 TITAN"), out var modeloCg))
        {
            await context.GaragemVirtual.AddAsync(new GaragemVirtual
            {
                Id = Guid.Parse("e611f1da-cd4a-4c9c-80ea-5cdac07887a8"),
                UsuarioId = motociclista.Id, ModeloMotoId = modeloCg.Id, AnoFabricacao = 2022,
                Apelido = "Titan 160 do Dia a Dia", FotoMotoUrl = "/seed/honda-cg160-titan.webp"
            });
        }
        if (modelosPorChave.TryGetValue(("YAMAHA", "FAZER FZ25"), out var modeloFz))
        {
            await context.GaragemVirtual.AddAsync(new GaragemVirtual
            {
                Id = Guid.Parse("58646842-6376-4903-878f-323973d90766"),
                UsuarioId = motociclista.Id, ModeloMotoId = modeloFz.Id, AnoFabricacao = 2023,
                Apelido = "Fazer 250 de Viagem", FotoMotoUrl = "/seed/yamaha-fazer-fz25.webp"
            });
        }

        await context.SaveChangesAsync();
        logger.LogInformation("Motociclista demonstrativo cadastrado com sucesso.");
        return motociclista;
    }

    private static async Task SeedLojasEEstoqueAsync(RadarPecasDbContext context, List<Peca> todasPecas, Usuario motociclista)
    {
        var emailsSeed = LojasCatalogo.Select(d => d.LojistaEmail).ToArray();
        var cnpjsSeed = LojasCatalogo.Select(d => d.Cnpj).ToArray();

        // Pré-carrega usuários e lojas existentes em 2 consultas em vez de 40+ roundtrips N+1
        var usuariosPorEmail = (await context.Usuarios
                .Where(u => emailsSeed.Contains(u.Email))
                .ToListAsync())
            .ToDictionary(u => u.Email, StringComparer.OrdinalIgnoreCase);

        var lojasPorCnpj = (await context.Lojas
                .Where(l => l.Cnpj != null && cnpjsSeed.Contains(l.Cnpj))
                .ToListAsync())
            .ToDictionary(l => l.Cnpj!, StringComparer.OrdinalIgnoreCase);

        // BCrypt(11) calculado de forma lazy apenas se algum lojista novo precisar ser inserido
        string? senhaPadraoLojista = null;
        var hoje = DateOnly.FromDateTime(DateTime.UtcNow);
        var novosUsuarios = new List<Usuario>();
        var novasLojas = new List<Loja>();
        var novosEstoques = new List<EstoqueLoja>();
        var novasEstatisticas = new List<EstatisticaOferta>();
        var novasAvaliacoes = new List<AvaliacaoLoja>();
        var houveAlteracao = false;

        foreach (var def in LojasCatalogo)
        {
            if (!usuariosPorEmail.TryGetValue(def.LojistaEmail, out var usuario))
            {
                senhaPadraoLojista ??= BCrypt.Net.BCrypt.HashPassword("Loja#2026", 11);
                usuario = new Usuario
                {
                    Id = Guid.Parse(def.UsuarioId),
                    Nome = def.LojistaNome,
                    Email = def.LojistaEmail,
                    SenhaHash = senhaPadraoLojista,
                    TipoUsuario = TipoUsuario.LOJISTA,
                    DataCadastro = DateTime.UtcNow
                };
                novosUsuarios.Add(usuario);
                usuariosPorEmail[def.LojistaEmail] = usuario;
                houveAlteracao = true;
            }

            var lojaGuid = Guid.Parse(def.LojaId);
            if (!lojasPorCnpj.TryGetValue(def.Cnpj, out var loja))
            {
                loja = new Loja
                {
                    Id = lojaGuid,
                    UsuarioId = usuario.Id,
                    NomeFantasia = def.NomeFantasia,
                    Cnpj = def.Cnpj,
                    EnderecoCompleto = def.Endereco,
                    Latitude = def.Lat,
                    Longitude = def.Lon,
                    TelefoneContato = def.Telefone,
                    EmailContato = def.Email,
                    HorariosFuncionamento = def.Horarios,
                    FotoPerfilUrl = def.FotoPerfil,
                    GaleriaFotosUrls = [def.GaleriaFoto],
                    Ativa = true
                };
                novasLojas.Add(loja);
                lojasPorCnpj[def.Cnpj] = loja;
                houveAlteracao = true;

                foreach (var peca in todasPecas)
                {
                    var precoBase = peca.Categoria switch
                    {
                        "Ignição" => 35.00m,
                        "Freios" => 48.50m,
                        "Filtros" => 28.00m,
                        "Transmissão" => 165.00m,
                        "Pneus" => 210.00m,
                        "Elétrica" => 180.00m,
                        "Lubrificantes" => 38.00m,
                        "Iluminação" => 85.00m,
                        "Cabos & Comandos" => 32.00m,
                        _ => 50.00m
                    };

                    var precoVenda = Math.Round(precoBase * def.Multiplicador, 2);
                    var emPromocao = def.PromoSkus.Contains(peca.Sku);
                    var estoque = new EstoqueLoja
                    {
                        LojaId = loja.Id,
                        PecaId = peca.Id,
                        QuantidadeEstoque = 10 + (peca.Id % 7) * 2,
                        AlertaEstoqueMinimo = 3,
                        PrecoVenda = precoVenda,
                        EmPromocao = emPromocao,
                        PrecoPromocional = emPromocao ? Math.Round(precoVenda * 0.86m, 2) : null,
                        DataInicioPromocao = emPromocao ? hoje.AddDays(-3) : null,
                        DataFimPromocao = emPromocao ? hoje.AddDays(15) : null,
                        DataAtualizacao = DateTime.UtcNow
                    };
                    novosEstoques.Add(estoque);

                    if (emPromocao)
                    {
                        novasEstatisticas.Add(new EstatisticaOferta
                        {
                            EstoqueLojaId = estoque.Id,
                            Visualizacoes = Random.Shared.Next(40, 150),
                            Cliques = Random.Shared.Next(8, 35),
                            DataRegistro = hoje
                        });
                    }
                }

                novasAvaliacoes.Add(new AvaliacaoLoja
                {
                    LojaId = loja.Id,
                    UsuarioId = motociclista.Id,
                    Nota = def.Nota,
                    Comentario = def.Comentario,
                    Recomenda = def.Nota >= 4,
                    DataAvaliacao = DateTime.UtcNow.AddDays(-2)
                });
            }
            else if (loja.Id == lojaGuid &&
                     CoordenadasAntigasDoSeed.TryGetValue(def.Cnpj, out var antigas) &&
                     loja.EnderecoCompleto == def.Endereco &&
                     loja.Latitude == antigas.Lat &&
                     loja.Longitude == antigas.Lon)
            {
                // Corrige apenas a localização original ainda legada, preservando edições feitas na loja.
                loja.Latitude = def.Lat;
                loja.Longitude = def.Lon;
                houveAlteracao = true;
            }
        }

        if (novosUsuarios.Count > 0) await context.Usuarios.AddRangeAsync(novosUsuarios);
        if (novasLojas.Count > 0) await context.Lojas.AddRangeAsync(novasLojas);
        if (novosEstoques.Count > 0) await context.EstoqueLojas.AddRangeAsync(novosEstoques);
        if (novasEstatisticas.Count > 0) await context.EstatisticasOferta.AddRangeAsync(novasEstatisticas);
        if (novasAvaliacoes.Count > 0) await context.AvaliacoesLoja.AddRangeAsync(novasAvaliacoes);

        if (houveAlteracao)
            await context.SaveChangesAsync();
    }

    private static async Task CorrigirImagensLegadasAsync(RadarPecasDbContext context)
    {
        var pecasMap = PecasCatalogo.ToDictionary(p => p.Sku, p => p.Foto, StringComparer.OrdinalIgnoreCase);
        var skus = pecasMap.Keys.ToArray();

        var pecasLegadas = await context.Pecas
            .Where(p => p.Sku != null && skus.Contains(p.Sku))
            .ToListAsync();

        var alterado = false;
        foreach (var p in pecasLegadas)
        {
            var urlAtual = p.FotoPecaUrl;
            if (!string.IsNullOrWhiteSpace(urlAtual) &&
                p.Sku != null &&
                pecasMap.TryGetValue(p.Sku, out var novaUrl) &&
                !string.Equals(urlAtual, novaUrl, StringComparison.OrdinalIgnoreCase) &&
                HostsLegados.Any(host => urlAtual.Contains(host, StringComparison.OrdinalIgnoreCase)))
            {
                p.FotoPecaUrl = novaUrl;
                alterado = true;
            }
        }

        var motosLegadas = await context.GaragemVirtual
            .Where(g => g.FotoMotoUrl != null && g.FotoMotoUrl.Contains("upload.wikimedia.org"))
            .ToListAsync();

        foreach (var m in motosLegadas)
        {
            if (m.FotoMotoUrl!.Contains("Honda_CG_150_Titan", StringComparison.OrdinalIgnoreCase))
            {
                m.FotoMotoUrl = "/seed/honda-cg160-titan.webp";
                alterado = true;
            }
            else if (m.FotoMotoUrl.Contains("YAMAHA_FZ-S", StringComparison.OrdinalIgnoreCase))
            {
                m.FotoMotoUrl = "/seed/yamaha-fazer-fz25.webp";
                alterado = true;
            }
        }

        if (alterado) await context.SaveChangesAsync();
    }
}
