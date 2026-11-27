using FinanceTracker.Application.Common.Interfaces;
using FinanceTracker.Application.Features.Transactions.Models;
using FinanceTracker.Domain.Enums;

namespace FinanceTracker.Application.Features.Transactions.Commands.CreateTransaction;

public record CreateTransactionCommand(
    decimal Amount,
    string Name,
    DateTime Date,
    TransactionType Type,
    Guid CategoryId,
    Guid? PaymentMethodId,
    string? Description = null,
    string? Notes = null,
    string? ReceiptUrl = null,
    bool IsCreditCardPurchase = false,
    Guid? CreditCardId = null,
    InstallmentDto? Installment = null,
    bool IsReimbursement = false,
    ReimbursementDto? Reimbursement = null,
    PaymentSourceType? PaymentSourceType = null,
    Guid? PaymentSourceId = null
) : IRequest<TransactionResponse>
{
    public Guid UserId { get; init; }
}
