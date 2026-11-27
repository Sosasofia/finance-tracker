using FinanceTracker.Application.Common.Interfaces;
using FinanceTracker.Application.Common.Interfaces.Security;
using FinanceTracker.Application.Features.PaymentSources.Commands.CreatePaymentSource;
using FinanceTracker.Application.Features.PaymentSources.Models;
using FinanceTracker.Application.Features.PaymentSources.Queries.GetPaymentSources;
using FinanceTracker.Domain.Enums;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using Microsoft.AspNetCore.RateLimiting;

namespace FinanceTracker.Server.Controllers;

[ApiController]
[Authorize]
[EnableRateLimiting("fixed")]
[Route("api/payment-sources")]
[Produces("application/json")]
[Consumes("application/json")]
public sealed class PaymentSourcesController(
    ICurrentUserService currentUserService,
    IRequestDispatcher mediator) : ControllerBase
{
    [HttpGet("bank-accounts")]
    public Task<IEnumerable<PaymentSourceDto>> GetBankAccounts(CancellationToken ct) =>
        GetByTypeAsync(PaymentSourceType.Transfer, ct);

    [HttpPost("bank-accounts")]
    public Task<ActionResult<PaymentSourceDto>> CreateBankAccount(
        [FromBody] CreateBankAccountRequest request,
        CancellationToken ct) =>
        CreateAsync(new CreatePaymentSourceCommand(
            PaymentSourceType.Transfer,
            request.BankName,
            request.AccountType,
            null,
            request.Alias,
            request.LastFourDigits,
            null,
            null,
            null), ct);

    [HttpGet("debit-cards")]
    public Task<IEnumerable<PaymentSourceDto>> GetDebitCards(CancellationToken ct) =>
        GetByTypeAsync(PaymentSourceType.Debit, ct);

    [HttpPost("debit-cards")]
    public Task<ActionResult<PaymentSourceDto>> CreateDebitCard(
        [FromBody] CreateDebitCardRequest request,
        CancellationToken ct) =>
        CreateAsync(new CreatePaymentSourceCommand(
            PaymentSourceType.Debit,
            request.BankName,
            null,
            request.Network,
            request.Alias,
            request.LastFourDigits,
            null,
            null,
            null), ct);

    [HttpGet("credit-cards")]
    public Task<IEnumerable<PaymentSourceDto>> GetCreditCards(CancellationToken ct) =>
        GetByTypeAsync(PaymentSourceType.CreditCard, ct);

    [HttpPost("credit-cards")]
    public Task<ActionResult<PaymentSourceDto>> CreateCreditCard(
        [FromBody] CreateCreditCardRequest request,
        CancellationToken ct) =>
        CreateAsync(new CreatePaymentSourceCommand(
            PaymentSourceType.CreditCard,
            request.BankName,
            null,
            request.Network,
            request.Alias,
            request.LastFourDigits,
            request.CreditLimit,
            request.ClosingDay,
            request.DueDay), ct);

    private async Task<IEnumerable<PaymentSourceDto>> GetByTypeAsync(
        PaymentSourceType type,
        CancellationToken ct) =>
        await mediator.Send(new GetPaymentSourcesQuery(currentUserService.UserId(), type), ct);

    private async Task<ActionResult<PaymentSourceDto>> CreateAsync(
        CreatePaymentSourceCommand command,
        CancellationToken ct)
    {
        var created = await mediator.Send(command with { UserId = currentUserService.UserId() }, ct);
        return Ok(created);
    }

    public sealed record CreateBankAccountRequest(
        string BankName,
        string AccountType,
        string? Alias,
        string? LastFourDigits);

    public sealed record CreateDebitCardRequest(
        string BankName,
        string Network,
        string? Alias,
        string LastFourDigits);

    public sealed record CreateCreditCardRequest(
        string BankName,
        string Network,
        string? Alias,
        string LastFourDigits,
        decimal CreditLimit,
        int? ClosingDay,
        int? DueDay);
}
