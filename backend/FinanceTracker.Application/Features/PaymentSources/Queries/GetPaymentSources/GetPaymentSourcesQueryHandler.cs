using FinanceTracker.Application.Common.Interfaces;
using FinanceTracker.Application.Features.PaymentSources.Models;
using FinanceTracker.Domain.Interfaces;

namespace FinanceTracker.Application.Features.PaymentSources.Queries.GetPaymentSources;

public sealed class GetPaymentSourcesQueryHandler(IPaymentSourceRepository repository)
    : IRequestHandler<GetPaymentSourcesQuery, IEnumerable<PaymentSourceDto>>
{
    public async Task<IEnumerable<PaymentSourceDto>> Handle(GetPaymentSourcesQuery query, CancellationToken ct)
    {
        var sources = await repository.GetByTypeAsync(query.UserId, query.Type, ct);
        return sources.Select(PaymentSourceDto.MapFrom);
    }
}
