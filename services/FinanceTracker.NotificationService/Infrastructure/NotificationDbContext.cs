using Microsoft.EntityFrameworkCore;
using FinanceTracker.NotificationService.Domain;

namespace FinanceTracker.NotificationService.Infrastructure;

public class NotificationDbContext : DbContext
{
    public NotificationDbContext(DbContextOptions<NotificationDbContext> options)
        : base(options)
    {
    }
    public DbSet<Notification> Notifications => Set<Notification>();
    protected override void OnModelCreating(ModelBuilder modelBuilder)
    {
        base.OnModelCreating(modelBuilder);
        modelBuilder.Entity<Notification>(entity =>
        {
            entity.HasKey(n => n.Id);
            entity.Property(n => n.Message).HasMaxLength(500).IsRequired();
            entity.Property(n => n.Type).HasMaxLength(50).IsRequired();
            entity.HasIndex(n => n.UserId);
            entity.HasIndex(n => n.CreatedAt);
        });
    }
}
