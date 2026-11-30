using FinanceTracker.Application.Features.Transactions;
using FinanceTracker.Domain.Entities;
using FinanceTracker.Domain.Enums;
using FinanceTracker.Domain.Interfaces;
using FluentValidation;
using Moq;

namespace FinanceTracker.Test.Features.Transactions;

public class PaymentSourceReferenceValidatorTests
{
    [Fact]
    public async Task ValidateAsync_RejectsSourceOwnedByAnotherUser()
    {
        var repository = new Mock<IPaymentSourceRepository>();
        repository
            .Setup(store => store.GetByIdForUserAsync(
                It.IsAny<Guid>(),
                It.IsAny<Guid>(),
                It.IsAny<CancellationToken>()))
            .ReturnsAsync((PaymentSource?)null);
        var sourceId = Guid.NewGuid();

        await Assert.ThrowsAsync<FinanceTracker.Application.Common.Exceptions.NotFoundException>(() =>
            PaymentSourceReferenceValidator.ValidateAsync(
                repository.Object,
                Guid.NewGuid(),
                PaymentSourceType.Debit,
                sourceId,
                null,
                false,
                null,
                CancellationToken.None));
    }

    [Fact]
    public async Task ValidateAsync_RequiresSelectionWhenDedicatedSourceExists()
    {
        var repository = new Mock<IPaymentSourceRepository>();
        var source = PaymentSource.Create(
            Guid.NewGuid(),
            PaymentSourceType.Debit,
            "Bank",
            null,
            "Visa",
            null,
            "1234",
            null,
            null,
            null);
        repository
            .Setup(store => store.GetByTypeAsync(
                source.UserId,
                PaymentSourceType.Debit,
                It.IsAny<CancellationToken>()))
            .ReturnsAsync(new[] { source });

        await Assert.ThrowsAsync<ValidationException>(() =>
            PaymentSourceReferenceValidator.ValidateAsync(
                repository.Object,
                source.UserId,
                PaymentSourceType.Debit,
                null,
                null,
                false,
                null,
                CancellationToken.None));
    }

    [Fact]
    public async Task ValidateAsync_RejectsCreditCardUntilMirrorIsSynchronized()
    {
        var repository = new Mock<IPaymentSourceRepository>();
        var source = PaymentSource.Create(
            Guid.NewGuid(),
            PaymentSourceType.CreditCard,
            "Bank",
            null,
            "Visa",
            null,
            "1234",
            5000m,
            15,
            25);
        repository
            .Setup(store => store.GetByIdForUserAsync(
                source.Id,
                source.UserId,
                It.IsAny<CancellationToken>()))
            .ReturnsAsync(source);

        await Assert.ThrowsAsync<ValidationException>(() =>
            PaymentSourceReferenceValidator.ValidateAsync(
                repository.Object,
                source.UserId,
                PaymentSourceType.CreditCard,
                source.Id,
                null,
                true,
                source.Id,
                CancellationToken.None));
    }
}
