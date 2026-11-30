using System.Text.Json;
using Confluent.Kafka;
using FinanceTracker.Application.Common.Interfaces;
using FinanceTracker.Domain.Events;
using Microsoft.Extensions.Configuration;
using Microsoft.Extensions.Logging;

namespace FinanceTracker.Infrastructure.Messaging;

public sealed class KafkaEventPublisher : IEventPublisher, IDisposable
{
    private static readonly JsonSerializerOptions EventJsonOptions = new()
    {
        PropertyNamingPolicy = JsonNamingPolicy.CamelCase
    };

    private readonly IProducer<string, string> _producer;
    private readonly ILogger<KafkaEventPublisher> _logger;

    public KafkaEventPublisher(IConfiguration config, ILogger<KafkaEventPublisher> logger)
    {
        _logger = logger;

        var producerConfig = new ProducerConfig
        {
            BootstrapServers = config["Kafka:BootstrapServers"] ?? "localhost:9092",
            Acks = Acks.All,
            EnableIdempotence = true,
            MessageSendMaxRetries = 3,
        };

        _producer = new ProducerBuilder<string, string>(producerConfig).Build();
    }

    public async Task PublishAsync<T>(T domainEvent, CancellationToken ct = default)
        where T : IDomainEvent
    {
        var message = new Message<string, string>
        {
            Key = domainEvent.EventId.ToString(),
            Value = JsonSerializer.Serialize(domainEvent, domainEvent.GetType(), EventJsonOptions)
        };

        try
        {
            var result = await _producer.ProduceAsync(domainEvent.EventType, message, ct);
            _logger.LogInformation(
                "Event published → topic: {Topic}, offset: {Offset}, eventId: {EventId}",
                result.Topic, result.Offset, domainEvent.EventId);
        }
        catch (ProduceException<string, string> ex)
        {
            _logger.LogError(ex, "Failed to publish event {EventType} to Kafka", domainEvent.EventType);
            throw;
        }
    }

    public void Dispose() => _producer?.Dispose();
}
