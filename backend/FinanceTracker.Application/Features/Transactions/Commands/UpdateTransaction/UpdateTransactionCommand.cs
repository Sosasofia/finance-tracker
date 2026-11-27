using FinanceTracker.Application.Common.Interfaces;
using FinanceTracker.Application.Features.Transactions.Models;
using FinanceTracker.Domain.Enums;

namespace FinanceTracker.Application.Features.Transactions.Commands.UpdateTransaction;

public record UpdateTransactionCommand(
    Guid Id,
    string Name,
    decimal Amount,
    DateTime Date,
    Guid? CategoryId,
    Guid? PaymentMethodId,
    string? Description = null,
    PaymentSourceType? PaymentSourceType = null,
    Guid? PaymentSourceId = null,
    bool? IsCreditCardPurchase = null,
    Guid? CreditCardId = null
) : IRequest<TransactionResponse>
{
    public Guid UserId { get; init; }
}
