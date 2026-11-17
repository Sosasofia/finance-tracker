using FinanceTracker.Application.Common.Interfaces;
using FinanceTracker.Domain.Events;
using Microsoft.Extensions.Logging;

namespace FinanceTracker.Infrastructure.Messaging;

public sealed class NoOpEventPublisher : IEventPublisher
{
    private readonly ILogger<NoOpEventPublisher> _logger;

    public NoOpEventPublisher(ILogger<NoOpEventPublisher> logger) => _logger = logger;

    public Task PublishAsync<T>(T domainEvent, CancellationToken ct = default)
        where T : IDomainEvent
    {
        _logger.LogDebug("[NoOp] Event not published (Kafka disabled): {EventType}", domainEvent.EventType);
        return Task.CompletedTask;
    }
}
