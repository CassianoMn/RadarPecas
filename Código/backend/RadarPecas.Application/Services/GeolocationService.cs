using RadarPecas.Application.Interfaces;

namespace RadarPecas.Application.Services;

public class GeolocationService : IGeolocationService
{
    private const double EarthRadiusKm = 6371.0;
    private const double DegToRad = Math.PI / 180.0;
    private const double RadToDeg = 180.0 / Math.PI;

    public decimal CalcularDistanciaKm(decimal lat1, decimal lon1, decimal lat2, decimal lon2)
    {
        if (lat1 == lat2 && lon1 == lon2) return 0m;

        var dLat = (double)(lat2 - lat1) * DegToRad;
        var dLon = (double)(lon2 - lon1) * DegToRad;
        var rLat1 = (double)lat1 * DegToRad;
        var rLat2 = (double)lat2 * DegToRad;

        var sinLat = Math.Sin(dLat * 0.5);
        var sinLon = Math.Sin(dLon * 0.5);
        var a = Math.Clamp(sinLat * sinLat + Math.Cos(rLat1) * Math.Cos(rLat2) * sinLon * sinLon, 0.0, 1.0);

        var distance = EarthRadiusKm * 2.0 * Math.Atan2(Math.Sqrt(a), Math.Sqrt(1.0 - a));
        return Math.Round((decimal)distance, 2);
    }

    public bool EstaDentroDoRaio(decimal lat1, decimal lon1, decimal lat2, decimal lon2, decimal raioKm) =>
        raioKm <= 0 || CalcularDistanciaKm(lat1, lon1, lat2, lon2) <= raioKm;

    public (decimal MinLat, decimal MaxLat, decimal MinLon, decimal MaxLon) CalcularBoundingBox(decimal lat, decimal lon, decimal raioKm)
    {
        if (raioKm <= 0 || lat is < -90m or > 90m || lon is < -180m or > 180m)
            return (-90m, 90m, -180m, 180m);

        // Raio angular exato na esfera (radianos) + folga de 0.1% para precisão numérica decimal/double.
        var angularRadius = ((double)raioKm / EarthRadiusKm) * 1.001;
        if (angularRadius >= Math.PI)
            return (-90m, 90m, -180m, 180m);

        var latRad = (double)lat * DegToRad;
        var minLatRad = latRad - angularRadius;
        var maxLatRad = latRad + angularRadius;

        // Se o círculo toca um dos polos, todas as longitudes são cobertas.
        if (minLatRad <= -Math.PI * 0.5 || maxLatRad >= Math.PI * 0.5)
        {
            return (
                Math.Clamp((decimal)(minLatRad * RadToDeg), -90m, 90m),
                Math.Clamp((decimal)(maxLatRad * RadToDeg), -90m, 90m),
                -180m,
                180m
            );
        }

        // Fórmula esférica exata (Jan Matuschek): deltaLon = asin(sin(r) / cos(lat)).
        var sinRatio = Math.Sin(angularRadius) / Math.Cos(latRad);
        if (sinRatio >= 1.0)
        {
            return (
                Math.Clamp((decimal)(minLatRad * RadToDeg), -90m, 90m),
                Math.Clamp((decimal)(maxLatRad * RadToDeg), -90m, 90m),
                -180m,
                180m
            );
        }

        var deltaLonDeg = Math.Asin(sinRatio) * RadToDeg;
        var minLat = Math.Clamp((decimal)(minLatRad * RadToDeg), -90m, 90m);
        var maxLat = Math.Clamp((decimal)(maxLatRad * RadToDeg), -90m, 90m);

        // Se cruza o antimeridiano (±180°), abre a faixa de longitude para garantir 0 falsos negativos.
        var lonDouble = (double)lon;
        if (lonDouble - deltaLonDeg < -180.0 || lonDouble + deltaLonDeg > 180.0)
            return (minLat, maxLat, -180m, 180m);

        return (
            minLat,
            maxLat,
            Math.Clamp((decimal)(lonDouble - deltaLonDeg), -180m, 180m),
            Math.Clamp((decimal)(lonDouble + deltaLonDeg), -180m, 180m)
        );
    }
}
