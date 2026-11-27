using FinanceTracker.Domain.Entities;
using FinanceTracker.Domain.Enums;
using FinanceTracker.Domain.Interfaces;
using FinanceTracker.Infrastructure.Persistence;
using Microsoft.EntityFrameworkCore;

namespace FinanceTracker.Infrastructure.Repositories;

public sealed class PaymentSourceRepository(ApplicationDbContext context) : IPaymentSourceRepository
{
    public async Task<IReadOnlyList<PaymentSource>> GetByTypeAsync(
        Guid userId,
        PaymentSourceType type,
        CancellationToken ct)
    {
        return await context.PaymentSources
            .AsNoTracking()
            .Where(source => source.UserId == userId && source.Type == type && source.IsActive)
            .OrderBy(source => source.Alias)
            .ToListAsync(ct);
    }

    public Task<PaymentSource?> GetByIdForUserAsync(Guid id, Guid userId, CancellationToken ct)
    {
        return context.PaymentSources
            .AsNoTracking()
            .FirstOrDefaultAsync(source =>
                source.Id == id && source.UserId == userId && source.IsActive, ct);
    }

    public async Task<PaymentSource> AddAsync(PaymentSource source, CancellationToken ct)
    {
        context.PaymentSources.Add(source);
        await context.SaveChangesAsync(ct);
        return source;
    }

    public async Task<PaymentSource> AddCreditCardWithOutboxAsync(
        PaymentSource source,
        OutboxMessage message,
        CancellationToken ct)
    {
        context.PaymentSources.Add(source);
        context.OutboxMessages.Add(message);
        await context.SaveChangesAsync(ct);
        return source;
    }

    public async Task MarkCreditCardSyncAsync(
        Guid eventId,
        Guid cardId,
        bool succeeded,
        string? error,
        CancellationToken ct)
    {
        var source = await context.PaymentSources
            .FirstOrDefaultAsync(candidate =>
                candidate.Id == cardId &&
                candidate.Type == PaymentSourceType.CreditCard, ct)
            ?? throw new InvalidOperationException($"Credit card {cardId} was not found.");

        if (succeeded)
        {
            source.MarkSynchronized();
        }
        else
        {
            source.MarkSynchronizationFailed(error ?? "Card-service synchronization failed.");
        }

        var outboxMessage = await context.OutboxMessages.FirstOrDefaultAsync(message => message.Id == eventId, ct);
        if (outboxMessage is not null)
        {
            if (succeeded)
            {
                outboxMessage.MarkPublished();
            }
            else
            {
                outboxMessage.RecordFailure(error ?? "Card-service synchronization failed.");
            }
        }

        await context.SaveChangesAsync(ct);
    }

    public async Task ImportLegacyCreditCardAsync(PaymentSource source, CancellationToken ct)
    {
        var existing = await context.PaymentSources
            .FirstOrDefaultAsync(candidate => candidate.Id == source.Id, ct);

        if (existing is null)
        {
            context.PaymentSources.Add(source);
        }
        else if (existing.Type == PaymentSourceType.CreditCard && existing.UserId == source.UserId)
        {
            existing.MarkSynchronized();
        }
        else
        {
            throw new InvalidOperationException(
                $"Payment source {source.Id} already exists with a different owner or type.");
        }

        await context.SaveChangesAsync(ct);
    }
}
