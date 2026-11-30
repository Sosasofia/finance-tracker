namespace FinanceTracker.Domain.Events;

public record TransactionCreatedEvent : IDomainEvent
{
    public Guid EventId { get; } = Guid.NewGuid();
    public DateTime OccurredOn { get; } = DateTime.UtcNow;
    public string EventType => "finance.transactions.created";

    public required Guid TransactionId { get; init; }
    public required Guid UserId { get; init; }
    public required decimal Amount { get; init; }
    public string Currency { get; init; } = "ARS";
    public required string Type { get; init; }   // "Income" | "Expense"
    public required string Name { get; init; }
    public required DateTime Date { get; init; }
    public string? CategoryName { get; init; }
    public bool IsCreditCardPurchase { get; init; } = false;
    public Guid? CreditCardId { get; init; }
    public int? Installments { get; init; } = 1;
}
