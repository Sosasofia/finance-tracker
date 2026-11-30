using System.Text.Json;
using FinanceTracker.Application.Features.PaymentSources.Commands.CreatePaymentSource;
using FinanceTracker.Domain.Entities;
using FinanceTracker.Domain.Enums;
using FinanceTracker.Domain.Events;
using FinanceTracker.Domain.Interfaces;
using Moq;

namespace FinanceTracker.Test.Features.PaymentSources;

public class CreatePaymentSourceCommandHandlerTests
{
    [Fact]
    public async Task Handle_CreditCard_SavesSourceAndMirrorEventTogether()
    {
        var repository = new Mock<IPaymentSourceRepository>();
        repository
            .Setup(store => store.AddCreditCardWithOutboxAsync(
                It.IsAny<PaymentSource>(),
                It.IsAny<OutboxMessage>(),
                It.IsAny<CancellationToken>()))
            .ReturnsAsync((PaymentSource source, OutboxMessage _, CancellationToken _) => source);

        var command = new CreatePaymentSourceCommand(
            PaymentSourceType.CreditCard,
            "Bank",
            null,
            "Visa",
            "Daily",
            "1234",
            5000m,
            15,
            25)
        {
            UserId = Guid.NewGuid()
        };

        var result = await new CreatePaymentSourceCommandHandler(repository.Object)
            .Handle(command, CancellationToken.None);

        repository.Verify(store => store.AddCreditCardWithOutboxAsync(
                It.Is<PaymentSource>(source =>
                    source.Id == result.Id &&
                    source.UserId == command.UserId &&
                    source.Type == PaymentSourceType.CreditCard &&
                    source.SyncStatus == PaymentSourceSyncStatus.Pending),
                It.Is<OutboxMessage>(message =>
                    message.EventType == "finance.cards.sync-requested" &&
                    JsonSerializer.Deserialize<CreditCardMirrorRequestedEvent>(
                        message.Payload,
                        new JsonSerializerOptions { PropertyNameCaseInsensitive = true })!.CardId == result.Id),
                It.IsAny<CancellationToken>()),
            Times.Once);

        Assert.Equal("Pending", result.SyncStatus);
    }
}
