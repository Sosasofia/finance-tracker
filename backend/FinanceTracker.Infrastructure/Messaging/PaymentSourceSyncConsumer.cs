using System.Text.Json;
using Confluent.Kafka;
using FinanceTracker.Domain.Entities;
using FinanceTracker.Domain.Enums;
using FinanceTracker.Domain.Events;
using FinanceTracker.Domain.Interfaces;
using Microsoft.Extensions.Configuration;
using Microsoft.Extensions.DependencyInjection;
using Microsoft.Extensions.Hosting;
using Microsoft.Extensions.Logging;

namespace FinanceTracker.Infrastructure.Messaging;

public sealed class PaymentSourceSyncConsumer(
    IConfiguration configuration,
    IServiceScopeFactory scopeFactory,
    ILogger<PaymentSourceSyncConsumer> logger) : BackgroundService
{
    private static readonly JsonSerializerOptions EventJsonOptions = new()
    {
        PropertyNameCaseInsensitive = true
    };

    protected override Task ExecuteAsync(CancellationToken stoppingToken)
    {
        return Task.Run(() => ConsumeAsync(stoppingToken), stoppingToken);
    }

    private async Task ConsumeAsync(CancellationToken ct)
    {
        var ackTopic = configuration["Kafka:CreditCardSyncAckTopic"] ?? "finance.cards.sync-acknowledged";
        var legacyTopic = configuration["Kafka:LegacyCreditCardImportTopic"] ?? "finance.cards.legacy-imported";
        var consumerConfig = new ConsumerConfig
        {
            BootstrapServers = configuration["Kafka:BootstrapServers"] ?? "localhost:9092",
            GroupId = configuration["Kafka:PaymentSourceConsumerGroup"] ?? "finance-tracker-payment-source-sync",
            AutoOffsetReset = AutoOffsetReset.Earliest,
            EnableAutoCommit = false
        };

        using var consumer = new ConsumerBuilder<Ignore, string>(consumerConfig).Build();
        consumer.Subscribe([ackTopic, legacyTopic]);

        try
        {
            while (!ct.IsCancellationRequested)
            {
                ConsumeResult<Ignore, string>? result;
                try
                {
                    result = consumer.Consume(ct);
                }
                catch (ConsumeException exception)
                {
                    logger.LogError(exception, "Failed to consume payment-source synchronization event.");
                    await Task.Delay(TimeSpan.FromSeconds(2), ct);
                    continue;
                }

                if (result is null)
                {
                    continue;
                }

                while (!ct.IsCancellationRequested)
                {
                    try
                    {
                        await ProcessMessageAsync(result, ct);
                        consumer.Commit(result);
                        break;
                    }
                    catch (OperationCanceledException) when (ct.IsCancellationRequested)
                    {
                        throw;
                    }
                    catch (Exception exception)
                    {
                        logger.LogError(
                            exception,
                            "Unable to process payment-source event {Topic}/{Partition}/{Offset}; it will be retried.",
                            result.Topic,
                            result.Partition,
                            result.Offset);
                        await Task.Delay(TimeSpan.FromSeconds(5), ct);
                    }
                }
            }
        }
        catch (OperationCanceledException) when (ct.IsCancellationRequested)
        {
        }
        finally
        {
            consumer.Close();
        }
    }

    private async Task ProcessMessageAsync(ConsumeResult<Ignore, string> result, CancellationToken ct)
    {
        using var scope = scopeFactory.CreateScope();
        var repository = scope.ServiceProvider.GetRequiredService<IPaymentSourceRepository>();

        if (result.Topic == (configuration["Kafka:CreditCardSyncAckTopic"] ?? "finance.cards.sync-acknowledged"))
        {
            var ack = JsonSerializer.Deserialize<CreditCardMirrorAcknowledgedEvent>(result.Message.Value, EventJsonOptions)
                ?? throw new JsonException("Credit-card synchronization acknowledgment was empty.");
            await repository.MarkCreditCardSyncAsync(
                ack.EventId,
                ack.CardId,
                ack.Succeeded,
                ack.Error,
                ct);
            return;
        }

        if (result.Topic == (configuration["Kafka:LegacyCreditCardImportTopic"] ?? "finance.cards.legacy-imported"))
        {
            var imported = JsonSerializer.Deserialize<LegacyCreditCardImportedEvent>(
                result.Message.Value,
                EventJsonOptions) ?? throw new JsonException("Legacy credit-card event was empty.");
            var source = PaymentSource.Create(
                imported.UserId,
                PaymentSourceType.CreditCard,
                imported.BankName,
                null,
                imported.Network,
                imported.Alias,
                imported.LastFourDigits,
                imported.CreditLimit,
                imported.ClosingDay,
                imported.DueDay,
                imported.CardId,
                isSynchronized: true,
                isActive: imported.IsActive);
            await repository.ImportLegacyCreditCardAsync(source, ct);
            return;
        }

        throw new InvalidOperationException($"Unexpected payment-source topic {result.Topic}.");
    }
}
