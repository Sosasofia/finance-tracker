namespace FinanceTracker.Domain.Events;

public sealed record CreditCardMirrorAcknowledgedEvent(
    Guid EventId,
    DateTime OccurredOn,
    Guid CardId,
    bool Succeeded,
    string? Error) : IDomainEvent
{
    public string EventType => "finance.cards.sync-acknowledged";
}
