using FinanceTracker.Domain.Enums;
using FinanceTracker.Domain.Interfaces;
using FluentValidation;

namespace FinanceTracker.Application.Features.Transactions;

public static class PaymentSourceReferenceValidator
{
    public static async Task ValidateAsync(
        IPaymentSourceRepository repository,
        Guid userId,
        PaymentSourceType? type,
        Guid? sourceId,
        Guid? paymentMethodId,
        bool isCreditCardPurchase,
        Guid? creditCardId,
        CancellationToken ct)
    {
        if (sourceId.HasValue)
        {
            var source = await repository.GetByIdForUserAsync(sourceId.Value, userId, ct)
                ?? throw new FinanceTracker.Application.Common.Exceptions.NotFoundException(
                    "Payment Source",
                    sourceId.Value);

            if (type != source.Type || (isCreditCardPurchase && creditCardId != source.Id))
            {
                throw new ValidationException(
                    "Payment source type or card ID does not match the selected source.");
            }

            if (isCreditCardPurchase && source.SyncStatus != PaymentSourceSyncStatus.Synced)
            {
                throw new ValidationException("The selected credit card is not synchronized with the card service yet.");
            }

            return;
        }

        if (type is not (PaymentSourceType.Debit or PaymentSourceType.Transfer))
        {
            return;
        }

        var configuredSources = await repository.GetByTypeAsync(userId, type.Value, ct);
        if (configuredSources.Count > 0 && !paymentMethodId.HasValue)
        {
            throw new ValidationException("Select a configured payment source.");
        }
    }
}
