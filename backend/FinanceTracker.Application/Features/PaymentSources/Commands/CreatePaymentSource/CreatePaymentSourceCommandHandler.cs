using System.Text.Json;
using FinanceTracker.Application.Common.Interfaces;
using FinanceTracker.Application.Features.PaymentSources.Models;
using FinanceTracker.Domain.Entities;
using FinanceTracker.Domain.Enums;
using FinanceTracker.Domain.Events;
using FinanceTracker.Domain.Interfaces;

namespace FinanceTracker.Application.Features.PaymentSources.Commands.CreatePaymentSource;

public sealed class CreatePaymentSourceCommandHandler(IPaymentSourceRepository repository)
    : IRequestHandler<CreatePaymentSourceCommand, PaymentSourceDto>
{
    private static readonly JsonSerializerOptions EventJsonOptions = new()
    {
        PropertyNamingPolicy = JsonNamingPolicy.CamelCase
    };

    public async Task<PaymentSourceDto> Handle(CreatePaymentSourceCommand command, CancellationToken ct)
    {
        var source = PaymentSource.Create(
            command.UserId,
            command.Type,
            command.BankName,
            command.AccountType,
            command.Network,
            command.Alias,
            command.LastFourDigits,
            command.CreditLimit,
            command.ClosingDay,
            command.DueDay);

        if (command.Type != PaymentSourceType.CreditCard)
        {
            return PaymentSourceDto.MapFrom(await repository.AddAsync(source, ct));
        }

        var mirrorEvent = new CreditCardMirrorRequestedEvent(
            Guid.NewGuid(),
            DateTime.UtcNow,
            source.Id,
            source.UserId,
            source.BankName,
            source.Network,
            source.Alias,
            source.LastFourDigits,
            source.CreditLimit,
            source.ClosingDay,
            source.DueDay);
        var outboxMessage = OutboxMessage.Create(
            mirrorEvent.EventId,
            mirrorEvent.EventType,
            JsonSerializer.Serialize(mirrorEvent, EventJsonOptions));

        var created = await repository.AddCreditCardWithOutboxAsync(source, outboxMessage, ct);
        return PaymentSourceDto.MapFrom(created);
    }
}
