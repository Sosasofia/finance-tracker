using System.Text.Json;
using FinanceTracker.Application.Common.Interfaces;
using FinanceTracker.Domain.Entities;
using FinanceTracker.Domain.Events;
using FinanceTracker.Domain.Interfaces;
using Microsoft.Extensions.DependencyInjection;
using Microsoft.Extensions.Hosting;
using Microsoft.Extensions.Logging;

namespace FinanceTracker.Infrastructure.Messaging;

public sealed class PaymentSourceOutboxProcessor(
    IServiceScopeFactory scopeFactory,
    ILogger<PaymentSourceOutboxProcessor> logger) : BackgroundService
{
    private static readonly JsonSerializerOptions EventJsonOptions = new()
    {
        PropertyNamingPolicy = JsonNamingPolicy.CamelCase
    };

    protected override async Task ExecuteAsync(CancellationToken stoppingToken)
    {
        while (!stoppingToken.IsCancellationRequested)
        {
            try
            {
                using var scope = scopeFactory.CreateScope();
                var outbox = scope.ServiceProvider.GetRequiredService<IOutboxMessageRepository>();
                var publisher = scope.ServiceProvider.GetRequiredService<IEventPublisher>();
                var messages = await outbox.GetPendingAsync(20, stoppingToken);

                if (messages.Count == 0)
                {
                    await Task.Delay(TimeSpan.FromSeconds(2), stoppingToken);
                    continue;
                }

                foreach (var message in messages)
                {
                    await ProcessMessageAsync(message, outbox, publisher, stoppingToken);
                }
            }
            catch (OperationCanceledException) when (stoppingToken.IsCancellationRequested)
            {
                break;
            }
            catch (Exception exception)
            {
                logger.LogError(exception, "Payment-source outbox processing failed.");
                await Task.Delay(TimeSpan.FromSeconds(5), stoppingToken);
            }
        }
    }

    private async Task ProcessMessageAsync(
        OutboxMessage message,
        IOutboxMessageRepository outbox,
        IEventPublisher publisher,
        CancellationToken ct)
    {
        try
        {
            if (message.EventType != "finance.cards.sync-requested")
            {
                throw new InvalidOperationException($"Unsupported outbox event type {message.EventType}.");
            }

            var mirrorEvent = JsonSerializer.Deserialize<CreditCardMirrorRequestedEvent>(
                message.Payload,
                EventJsonOptions) ?? throw new JsonException("Credit-card mirror event payload was empty.");
            if (mirrorEvent.EventId != message.Id ||
                mirrorEvent.CardId == Guid.Empty ||
                mirrorEvent.UserId == Guid.Empty)
            {
                throw new JsonException("Credit-card mirror event identifiers are invalid.");
            }

            await publisher.PublishAsync(mirrorEvent, ct);
            message.RecordDispatched();
        }
        catch (Exception exception) when (exception is not OperationCanceledException)
        {
            message.RecordFailure(exception.Message);
            logger.LogWarning(
                exception,
                "Failed to publish payment-source outbox message {OutboxMessageId}.",
                message.Id);
        }

        await outbox.SaveChangesAsync(ct);
    }
}
