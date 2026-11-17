using System;
using Microsoft.EntityFrameworkCore.Migrations;

#nullable disable

namespace FinanceTracker.Infrastructure.Persistence.Migrations
{
    /// <inheritdoc />
    public partial class AddCreditCardIdToTransactions : Migration
    {
        /// <inheritdoc />
        protected override void Up(MigrationBuilder migrationBuilder)
        {
            migrationBuilder.DropIndex(
                name: "IX_transaction_UserId",
                table: "transaction");

            migrationBuilder.AddColumn<Guid>(
                name: "CreditCardId",
                table: "transaction",
                type: "uniqueidentifier",
                nullable: true);

            migrationBuilder.CreateIndex(
                name: "IX_transaction_UserId_CreditCardId",
                table: "transaction",
                columns: new[] { "UserId", "CreditCardId" });
        }

        /// <inheritdoc />
        protected override void Down(MigrationBuilder migrationBuilder)
        {
            migrationBuilder.DropIndex(
                name: "IX_transaction_UserId_CreditCardId",
                table: "transaction");

            migrationBuilder.DropColumn(
                name: "CreditCardId",
                table: "transaction");

            migrationBuilder.CreateIndex(
                name: "IX_transaction_UserId",
                table: "transaction",
                column: "UserId");
        }
    }
}
