using FinanceTracker.Application.Common.Exceptions;
using FinanceTracker.Application.Common.Interfaces;
using FinanceTracker.Application.Features.Transactions.Models;
using FinanceTracker.Domain.Entities;
using FinanceTracker.Domain.Interfaces;
using FinanceTracker.Domain.ValueObjects;

namespace FinanceTracker.Application.Features.Transactions.Commands.CreateTransaction;

public class CreateTransactionCommandHandler : IRequestHandler<CreateTransactionCommand, TransactionResponse>
{
    private readonly ITransactionRepository _transactionRepository;
    private readonly ICategoryRepository _categoryRepository;
    private readonly IPaymentMethodRepository _paymentMethodRepository;
    private readonly IPaymentSourceRepository _paymentSourceRepository;
    private readonly IReceiptRepository _receiptRepository;
    private readonly IEventPublisher _eventPublisher;

    public CreateTransactionCommandHandler(
        ITransactionRepository transactionRepository,
        ICategoryRepository categoryRepository,
        IPaymentMethodRepository paymentMethodRepository,
        IPaymentSourceRepository paymentSourceRepository,
        IReceiptRepository receiptRepository,
        IEventPublisher eventPublisher)
    {
        _transactionRepository = transactionRepository;
        _categoryRepository = categoryRepository;
        _paymentMethodRepository = paymentMethodRepository;
        _paymentSourceRepository = paymentSourceRepository;
        _receiptRepository = receiptRepository;
        _eventPublisher = eventPublisher;
    }

    public async Task<TransactionResponse> Handle(CreateTransactionCommand command, CancellationToken ct)
    {
        var category = await _categoryRepository.GetByIdAsync(command.CategoryId, command.UserId, ct)
            ?? throw new NotFoundException("Category", command.CategoryId);

        if (command.PaymentMethodId.HasValue)
        {
            _ = await _paymentMethodRepository.GetByIdAsync(command.PaymentMethodId.Value, command.UserId, ct)
                ?? throw new NotFoundException("Payment Method", command.PaymentMethodId.Value);
        }

        await PaymentSourceReferenceValidator.ValidateAsync(
            _paymentSourceRepository,
            command.UserId,
            command.PaymentSourceType,
            command.PaymentSourceId,
            command.PaymentMethodId,
            command.IsCreditCardPurchase,
            command.CreditCardId,
            ct);

        var amount = Money.Create(command.Amount);
        var utcDate = command.Date.Kind == DateTimeKind.Utc
            ? command.Date
            : command.Date.ToUniversalTime();

        var transaction = Transaction.Create(
            amount,
            command.Name,
            utcDate,
            command.Type,
            command.UserId,
            command.CategoryId,
            command.PaymentMethodId,
            command.IsCreditCardPurchase,
            command.CreditCardId,
            command.Installment?.Number,
            command.PaymentSourceType,
            command.PaymentSourceId
        );

        if (!string.IsNullOrWhiteSpace(command.Description))
        {
            transaction.UpdateDetails(transaction.Name, command.Description);
        }

        if (!string.IsNullOrWhiteSpace(command.Notes))
        {
            transaction.UpdateNotes(command.Notes);
        }

        if (!string.IsNullOrWhiteSpace(command.ReceiptUrl))
        {
            transaction.AttachReceipt(command.ReceiptUrl);
            if (Guid.TryParse(command.ReceiptUrl, out var receiptId))
            {
                var receipt = await _receiptRepository.GetByIdAndUserAsync(
                    receiptId, command.UserId, ct);
                receipt?.AttachToTransaction(transaction.Id);
            }
        }

        if (command.IsCreditCardPurchase && command.Installment != null)
        {
            transaction.GenerateInstallments(command.Installment.Number);
        }

        if (command.IsReimbursement && command.Reimbursement != null)
        {
            var rAmount = Money.Create(command.Reimbursement.Amount);
            transaction.AddReimbursement(rAmount, command.Reimbursement.Reason ?? "No reason provided");
        }

        await _transactionRepository.AddTransactionAsync(transaction, ct);

        foreach (var domainEvent in transaction.DomainEvents)
        {
            await _eventPublisher.PublishAsync(domainEvent, ct);
        }

        transaction.ClearDomainEvents();

        if (!string.IsNullOrWhiteSpace(command.ReceiptUrl))
        {
            await _receiptRepository.SaveChangesAsync(ct);
        }

        return TransactionResponse.MapFrom(transaction);
    }
}
