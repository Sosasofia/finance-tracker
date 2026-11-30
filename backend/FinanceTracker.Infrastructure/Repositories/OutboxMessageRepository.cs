using FinanceTracker.Domain.Entities;
using FinanceTracker.Domain.Interfaces;
using FinanceTracker.Infrastructure.Persistence;
using Microsoft.EntityFrameworkCore;

namespace FinanceTracker.Infrastructure.Repositories;

public sealed class OutboxMessageRepository(ApplicationDbContext context) : IOutboxMessageRepository
{
    public async Task<IReadOnlyList<OutboxMessage>> GetPendingAsync(int batchSize, CancellationToken ct)
    {
        return await context.OutboxMessages
            .Where(message => message.PublishedAt == null && message.NextAttemptAt <= DateTime.UtcNow)
            .OrderBy(message => message.CreatedAt)
            .Take(batchSize)
            .ToListAsync(ct);
    }

    public Task SaveChangesAsync(CancellationToken ct) => context.SaveChangesAsync(ct);
}
