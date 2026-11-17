namespace FinanceTracker.Domain.Events;

public record TransactionDeletedEvent : IDomainEvent
{
    public Guid EventId { get; } = Guid.NewGuid();
    public DateTime OccurredOn { get; } = DateTime.UtcNow;
    public string EventType => "finance.transactions.deleted";

    public required Guid TransactionId { get; init; }
    public required Guid UserId { get; init; }
}
