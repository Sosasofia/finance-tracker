using FinanceTracker.Domain.Enums;
using FluentValidation;

namespace FinanceTracker.Application.Features.PaymentSources.Commands.CreatePaymentSource;

public sealed class CreatePaymentSourceCommandValidator : AbstractValidator<CreatePaymentSourceCommand>
{
    public CreatePaymentSourceCommandValidator()
    {
        RuleFor(command => command.Type)
            .Must(type => type is PaymentSourceType.Debit or PaymentSourceType.CreditCard or PaymentSourceType.Transfer)
            .WithMessage("A persisted payment source must be a debit card, credit card, or bank account.");

        When(command => command.Type is PaymentSourceType.Debit or PaymentSourceType.CreditCard, () =>
        {
            RuleFor(command => command.BankName).NotEmpty().MaximumLength(100);
            RuleFor(command => command.LastFourDigits)
                .NotEmpty()
                .Matches(@"^\d{4}$");
        });

        When(command => command.Type == PaymentSourceType.Debit, () =>
        {
            RuleFor(command => command.Network).NotEmpty().MaximumLength(50);
        });

        When(command => command.Type == PaymentSourceType.CreditCard, () =>
        {
            RuleFor(command => command.Network).NotEmpty().MaximumLength(50);
            RuleFor(command => command.CreditLimit).GreaterThan(0);
            RuleFor(command => command.ClosingDay).InclusiveBetween(1, 31);
            RuleFor(command => command.DueDay).InclusiveBetween(1, 31);
        });

        When(command => command.Type == PaymentSourceType.Transfer, () =>
        {
            RuleFor(command => command.BankName).NotEmpty().MaximumLength(100);
            RuleFor(command => command.AccountType).NotEmpty().MaximumLength(50);
        });

        RuleFor(command => command.Alias).MaximumLength(100);
    }
}
