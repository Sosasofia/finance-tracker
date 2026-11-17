using FinanceTracker.Domain.Events;

namespace FinanceTracker.Application.Common.Interfaces;

public interface IEventPublisher
{
    Task PublishAsync<T>(T domainEvent, CancellationToken ct = default)
        where T : IDomainEvent;
}
