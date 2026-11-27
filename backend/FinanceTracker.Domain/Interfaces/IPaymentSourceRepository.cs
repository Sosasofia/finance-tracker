using FinanceTracker.Domain.Entities;
using FinanceTracker.Domain.Enums;

namespace FinanceTracker.Domain.Interfaces;

public interface IPaymentSourceRepository
{
    Task<IReadOnlyList<PaymentSource>> GetByTypeAsync(Guid userId, PaymentSourceType type, CancellationToken ct);
    Task<PaymentSource?> GetByIdForUserAsync(Guid id, Guid userId, CancellationToken ct);
    Task<PaymentSource> AddAsync(PaymentSource source, CancellationToken ct);
    Task<PaymentSource> AddCreditCardWithOutboxAsync(PaymentSource source, OutboxMessage message, CancellationToken ct);
    Task MarkCreditCardSyncAsync(Guid eventId, Guid cardId, bool succeeded, string? error, CancellationToken ct);
    Task ImportLegacyCreditCardAsync(PaymentSource source, CancellationToken ct);
}
