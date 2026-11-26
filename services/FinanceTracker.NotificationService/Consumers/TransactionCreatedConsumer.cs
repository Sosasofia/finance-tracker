using System.Text.Json;
using Confluent.Kafka;
using FinanceTracker.NotificationService.Domain;
using FinanceTracker.NotificationService.Infrastructure;

namespace FinanceTracker.NotificationService.Consumers;

public class TransactionCreatedConsumer : BackgroundService
{
    private readonly IConsumer<string, string> _consumer;
    private readonly IServiceScopeFactory _scopeFactory;
    private readonly ILogger<TransactionCreatedConsumer> _logger;

    public TransactionCreatedConsumer(
        IConfiguration config,
        IServiceScopeFactory scopeFactory,
        ILogger<TransactionCreatedConsumer> logger)
    {
        _scopeFactory = scopeFactory;
        _logger = logger;

        var consumerConfig = new ConsumerConfig
        {
            BootstrapServers = config["Kafka:BootstrapServers"] ?? "localhost:9092",
            GroupId = "notification-service-group",
            AutoOffsetReset = AutoOffsetReset.Earliest,
            EnableAutoCommit = false,
        };

        _consumer = new ConsumerBuilder<string, string>(consumerConfig).Build();
    }

    protected override async Task ExecuteAsync(CancellationToken ct)
    {
        _consumer.Subscribe("finance.transactions.created");
        _logger.LogInformation("🔔 Notification consumer started");

        await Task.Run(() =>
        {
            while (!ct.IsCancellationRequested)
            {
                try
                {
                    var result = _consumer.Consume(ct);
                    var payload = JsonSerializer.Deserialize<TransactionEvent>(result.Message.Value,
                        new JsonSerializerOptions { PropertyNameCaseInsensitive = true });

                    if (payload is not null)
                    {
                        ProcessNotification(payload);
                    }

                    _consumer.Commit(result);
                }
                catch (OperationCanceledException) { break; }
                catch (Exception ex)
                {
                    _logger.LogError(ex, "Error processing notification event");
                }
            }
        }, ct);
    }

    private void ProcessNotification(TransactionEvent tx)
    {
        if (tx.Type == "Expense" && tx.Amount > 50_000)
        {
            _logger.LogWarning(
                "⚠️  HIGH VALUE EXPENSE: User {UserId} spent ${Amount} on '{Name}'",
                tx.UserId, tx.Amount, tx.Name);

            using var scope = _scopeFactory.CreateScope();
            var db = scope.ServiceProvider.GetRequiredService<NotificationDbContext>();

            db.Notifications.Add(new Notification
            {
                Id = Guid.NewGuid(),
                UserId = tx.UserId,
                Message = $"Gasto importante: {tx.Name} por ${tx.Amount:N0}",
                Type = "HighValueExpense",
                CreatedAt = DateTime.UtcNow,
                IsRead = false
            });
            db.SaveChanges();
        }
    }

    public override void Dispose()
    {
        _consumer?.Close();
        _consumer?.Dispose();
        base.Dispose();
    }
}

public record TransactionEvent(
    Guid TransactionId,
    Guid UserId,
    decimal Amount,
    string Type,
    string Name,
    string Currency
);
