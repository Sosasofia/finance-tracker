namespace FinanceTracker.Domain.Entities;

public class OutboxMessage
{
    public Guid Id { get; private set; }
    public string EventType { get; private set; }
    public string Payload { get; private set; }
    public DateTime CreatedAt { get; private set; }
    public DateTime NextAttemptAt { get; private set; }
    public DateTime? PublishedAt { get; private set; }
    public int Attempts { get; private set; }
    public string? LastError { get; private set; }

    private OutboxMessage() { }

    public static OutboxMessage Create(Guid id, string eventType, string payload)
    {
        return new OutboxMessage
        {
            Id = id,
            EventType = eventType,
            Payload = payload,
            CreatedAt = DateTime.UtcNow,
            NextAttemptAt = DateTime.UtcNow
        };
    }

    public void MarkPublished()
    {
        PublishedAt = DateTime.UtcNow;
        LastError = null;
    }

    public void RecordDispatched()
    {
        Attempts++;
        LastError = null;
        NextAttemptAt = DateTime.UtcNow.AddSeconds(30);
    }

    public void RecordFailure(string error)
    {
        Attempts++;
        LastError = error.Length <= 2000 ? error : error[..2000];
        var delaySeconds = Math.Min(Math.Pow(2, Math.Min(Attempts, 8)), 300);
        NextAttemptAt = DateTime.UtcNow.AddSeconds(delaySeconds);
    }
}
