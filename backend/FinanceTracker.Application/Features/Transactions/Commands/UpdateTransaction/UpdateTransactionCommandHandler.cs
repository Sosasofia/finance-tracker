using FinanceTracker.Application.Common.Exceptions;
using FinanceTracker.Application.Common.Interfaces;
using FinanceTracker.Application.Features.Transactions;
using FinanceTracker.Application.Features.Transactions.Models;
using FinanceTracker.Domain.Interfaces;
using FinanceTracker.Domain.ValueObjects;

namespace FinanceTracker.Application.Features.Transactions.Commands.UpdateTransaction;

public class UpdateTransactionCommandHandler : IRequestHandler<UpdateTransactionCommand, TransactionResponse>
{
    private readonly ITransactionRepository _transactionRepository;
    private readonly IPaymentSourceRepository _paymentSourceRepository;

    public UpdateTransactionCommandHandler(
        ITransactionRepository repository,
        IPaymentSourceRepository paymentSourceRepository)
    {
        _transactionRepository = repository;
        _paymentSourceRepository = paymentSourceRepository;
    }

    public async Task<TransactionResponse> Handle(UpdateTransactionCommand command, CancellationToken ct)
    {
        var transaction = await _transactionRepository.GetTransactionsByIdAndUserAsync(command.Id, command.UserId, ct);

        if (transaction == null)
        {
            throw new NotFoundException($"Transaction {command.Id} was not found.");
        }

        if (command.PaymentSourceType.HasValue || command.PaymentSourceId.HasValue)
        {
            await PaymentSourceReferenceValidator.ValidateAsync(
                _paymentSourceRepository,
                command.UserId,
                command.PaymentSourceType,
                command.PaymentSourceId,
                command.PaymentMethodId,
                command.IsCreditCardPurchase ?? false,
                command.CreditCardId,
                ct);
        }

        transaction.UpdateDetails(command.Name, command.Description);
        transaction.ChangeAmount(Money.Create(command.Amount));
        transaction.ChangeDate(command.Date);

        if (command.CategoryId.HasValue)
        {
            transaction.AssignCategory(command.CategoryId.Value);
        }
        else
        {
            transaction.RemoveCategory();
        }

        if (command.PaymentSourceType.HasValue)
        {
            transaction.UpdatePaymentSource(
                command.PaymentSourceType.Value,
                command.PaymentSourceId,
                command.PaymentMethodId,
                command.IsCreditCardPurchase ?? false,
                command.CreditCardId);
        }
        else if (command.PaymentMethodId.HasValue)
        {
            transaction.AssignPaymentMethod(command.PaymentMethodId.Value);
        }
        else
        {
            transaction.RemovePaymentMethod();
        }

        await _transactionRepository.UpdateTransactionAsync(transaction, ct);

        return TransactionResponse.MapFrom(transaction);
    }
}
