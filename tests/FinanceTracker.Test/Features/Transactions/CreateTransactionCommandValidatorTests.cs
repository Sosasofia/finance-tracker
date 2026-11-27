using FinanceTracker.Application.Features.Transactions.Commands.CreateTransaction;
using FinanceTracker.Application.Features.Transactions.Validators;
using FinanceTracker.Domain.Enums;

namespace FinanceTracker.Test.Features.Transactions;

public class CreateTransactionCommandValidatorTests
{
    [Fact]
    public void Validate_AllowsExplicitPaymentSourceWithoutLegacyPaymentMethod()
    {
        var command = new CreateTransactionCommand(
            25m,
            "Coffee",
            DateTime.UtcNow,
            TransactionType.Expense,
            Guid.NewGuid(),
            null,
            PaymentSourceType: PaymentSourceType.Cash);

        var result = new CreateTransactionCommandValidator().Validate(command);

        Assert.True(result.IsValid, string.Join("; ", result.Errors.Select(error => error.ErrorMessage)));
    }

    [Fact]
    public void Validate_RequiresPaymentMethodOrPaymentSourceForExpense()
    {
        var command = new CreateTransactionCommand(
            25m,
            "Coffee",
            DateTime.UtcNow,
            TransactionType.Expense,
            Guid.NewGuid(),
            null);

        var result = new CreateTransactionCommandValidator().Validate(command);

        Assert.Contains(result.Errors, error =>
            error.ErrorMessage == "A payment method or payment source type is required for expenses.");
    }
}
