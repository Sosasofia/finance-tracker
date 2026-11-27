using FinanceTracker.Application.Common.Interfaces;
using FinanceTracker.Application.Features.PaymentSources.Models;
using FinanceTracker.Domain.Enums;

namespace FinanceTracker.Application.Features.PaymentSources.Queries.GetPaymentSources;

public record GetPaymentSourcesQuery(Guid UserId, PaymentSourceType Type)
    : IRequest<IEnumerable<PaymentSourceDto>>;
