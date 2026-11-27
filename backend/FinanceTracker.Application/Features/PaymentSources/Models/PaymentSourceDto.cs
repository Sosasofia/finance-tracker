using FinanceTracker.Domain.Entities;

namespace FinanceTracker.Application.Features.PaymentSources.Models;

public record PaymentSourceDto(
    Guid Id,
    Guid UserId,
    string Type,
    string? BankName,
    string? AccountType,
    string? Network,
    string? Alias,
    string? LastFourDigits,
    decimal? CreditLimit,
    int? ClosingDay,
    int? DueDay,
    bool Active,
    string SyncStatus,
    string? SyncError)
{
    public static PaymentSourceDto MapFrom(PaymentSource source) => new(
        source.Id,
        source.UserId,
        source.Type.ToString(),
        source.BankName,
        source.AccountType,
        source.Network,
        source.Alias,
        source.LastFourDigits,
        source.CreditLimit,
        source.ClosingDay,
        source.DueDay,
        source.IsActive,
        source.SyncStatus.ToString(),
        source.SyncError);
}
