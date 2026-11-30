using FinanceTracker.Application.Common.Interfaces;
using FinanceTracker.Application.Features.PaymentSources.Models;
using FinanceTracker.Domain.Enums;

namespace FinanceTracker.Application.Features.PaymentSources.Commands.CreatePaymentSource;

public record CreatePaymentSourceCommand(
    PaymentSourceType Type,
    string? BankName,
    string? AccountType,
    string? Network,
    string? Alias,
    string? LastFourDigits,
    decimal? CreditLimit,
    int? ClosingDay,
    int? DueDay) : IRequest<PaymentSourceDto>
{
    public Guid UserId { get; init; }
}
