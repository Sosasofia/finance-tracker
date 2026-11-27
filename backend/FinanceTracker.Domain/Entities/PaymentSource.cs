using FinanceTracker.Domain.Enums;
using FinanceTracker.Domain.Exceptions;

namespace FinanceTracker.Domain.Entities;

public class PaymentSource
{
    public Guid Id { get; private set; }
    public Guid UserId { get; private set; }
    public PaymentSourceType Type { get; private set; }
    public string? BankName { get; private set; }
    public string? AccountType { get; private set; }
    public string? Network { get; private set; }
    public string? Alias { get; private set; }
    public string? LastFourDigits { get; private set; }
    public decimal? CreditLimit { get; private set; }
    public int? ClosingDay { get; private set; }
    public int? DueDay { get; private set; }
    public bool IsActive { get; private set; }
    public PaymentSourceSyncStatus SyncStatus { get; private set; }
    public string? SyncError { get; private set; }
    public DateTime CreatedAt { get; private set; }

    private PaymentSource() { }

    public static PaymentSource Create(
        Guid userId,
        PaymentSourceType type,
        string? bankName,
        string? accountType,
        string? network,
        string? alias,
        string? lastFourDigits,
        decimal? creditLimit,
        int? closingDay,
        int? dueDay,
        Guid? id = null,
        bool isSynchronized = false,
        bool isActive = true)
    {
        if (userId == Guid.Empty)
        {
            throw new DomainException("Payment source must belong to a user.");
        }

        if (type == PaymentSourceType.Cash)
        {
            throw new DomainException("Cash is not a persisted payment source.");
        }

        if (type == PaymentSourceType.CreditCard &&
            (creditLimit is <= 0 || closingDay is < 1 or > 31 || dueDay is < 1 or > 31))
        {
            throw new DomainException("Credit cards require a positive limit and valid statement days.");
        }

        return new PaymentSource
        {
            Id = id ?? Guid.NewGuid(),
            UserId = userId,
            Type = type,
            BankName = bankName,
            AccountType = accountType,
            Network = network,
            Alias = alias,
            LastFourDigits = lastFourDigits,
            CreditLimit = creditLimit,
            ClosingDay = closingDay,
            DueDay = dueDay,
            IsActive = isActive,
            SyncStatus = type == PaymentSourceType.CreditCard
                ? (isSynchronized ? PaymentSourceSyncStatus.Synced : PaymentSourceSyncStatus.Pending)
                : PaymentSourceSyncStatus.NotRequired,
            CreatedAt = DateTime.UtcNow
        };
    }

    public void MarkSynchronized()
    {
        if (Type != PaymentSourceType.CreditCard)
        {
            throw new DomainException("Only credit cards are synchronized with the card service.");
        }

        SyncStatus = PaymentSourceSyncStatus.Synced;
        SyncError = null;
    }

    public void MarkSynchronizationFailed(string error)
    {
        if (Type != PaymentSourceType.CreditCard)
        {
            throw new DomainException("Only credit cards are synchronized with the card service.");
        }

        SyncStatus = PaymentSourceSyncStatus.Failed;
        var message = string.IsNullOrWhiteSpace(error) ? "Card-service synchronization failed." : error;
        SyncError = message.Length <= 1000 ? message : message[..1000];
    }
}
