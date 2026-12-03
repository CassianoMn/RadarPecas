using RadarPecas.Application.Interfaces;

namespace RadarPecas.Infrastructure.Services;

public class PasswordHasherService : IPasswordHasherService
{
    public const int DefaultWorkFactor = 11;
    private readonly int _workFactor;

    public PasswordHasherService(int workFactor = DefaultWorkFactor)
    {
        _workFactor = Math.Clamp(workFactor, 4, 14);
    }

    public string HashPassword(string password) =>
        BCrypt.Net.BCrypt.HashPassword(password, workFactor: _workFactor);

    public bool VerifyPassword(string password, string hashedPassword)
    {
        try
        {
            return BCrypt.Net.BCrypt.Verify(password, hashedPassword);
        }
        catch
        {
            return false;
        }
    }
}
