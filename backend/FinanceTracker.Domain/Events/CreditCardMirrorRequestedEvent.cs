namespace FinanceTracker.Domain.Events;

public sealed record CreditCardMirrorRequestedEvent(
    Guid EventId,
    DateTime OccurredOn,
    Guid CardId,
    Guid UserId,
    string? BankName,
    string? Network,
    string? Alias,
    string? LastFourDigits,
    decimal? CreditLimit,
    int? ClosingDay,
    int? DueDay) : IDomainEvent
{
    public string EventType => "finance.cards.sync-requested";
}
