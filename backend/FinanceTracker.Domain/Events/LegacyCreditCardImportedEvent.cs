namespace FinanceTracker.Domain.Events;

public sealed record LegacyCreditCardImportedEvent(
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
    int? DueDay,
    bool IsActive) : IDomainEvent
{
    public string EventType => "finance.cards.legacy-imported";
}
