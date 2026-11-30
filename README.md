# FinanceTracker

FinanceTracker is a web app for keeping track of income, expenses, and spending
habits in one place. Users can sign in, record transactions, view monthly
statistics, and export their data.

## What it includes

- Google or email/password sign-in
- Income and expense tracking
- Categories, filters, search, and date ranges
- Monthly balance and spending analytics
- CSV and Excel exports
- Receipt scanning with Azure AI Document Intelligence

## Technology

- **Web app:** Angular and TypeScript
- **API:** .NET 8 and ASP.NET Core
- **Database:** SQL Server with Entity Framework Core
- **Authentication:** Google sign-in and JWT
- **UI:** Angular Material
- **Hosting:** Azure App Service (API) and Vercel (web app)

## Run it locally

You need the .NET 8 SDK, Node.js, npm, and access to a SQL Server database.

1. Configure the required API secrets and connection string. See the
   [setup guide](docs/3-Setup.md).
2. Install the frontend dependencies once:

   ```powershell
   cd frontend
   npm install
   cd ..
   ```

3. Start the backend and frontend together through the configured SPA proxy:

   ```powershell
   dotnet run --project backend\FinanceTracker.Server --launch-profile https
   ```

The backend launch profile starts the Angular development server through the
ASP.NET Core SPA proxy. The application is available at
`https://localhost:57861/`.

## AI-Assisted Development & Agent Harness

This repository is configured with a structured AI agent harness to keep code generation grounded in the project's Clean Architecture, security boundaries, and CI checks:

* **Repository Guardrails [`copilot-instructions.md`](.github\copilot-instructions.md):** Defines architectural boundaries (Domain invariants, application-owned request/handler contracts, `ICurrentUserService` scoping, and soft-delete filters), documentation sync rules, and deterministic verification commands (`dotnet format`, xUnit, ESLint, and headless Karma specs) that agents run before completing a task.
* **Modular Skill Library [`.agents/skills/`](.agents\skills):** Stack-specific, on-demand skills for `.NET` best practices, `EF Core`, `C#` async patterns, `Angular` development, clean code/design pattern reviews, and Excalidraw architecture diagramming.
* **Read-Only MCP Grounding [`.agents/mcp_config.json`](.agents\mcp_config.json):** Connects the `@angular/cli` MCP server with `--read-only` enabled, giving agents live, least-privilege access to Angular CLI and workspace context without permitting unreviewed mutations.
* **Spec-Driven Workflow:** Features are built in isolated sessions using a `/plan` approval gate prior to implementation to prevent context rot and framework hallucinations.

## Future features

- Dark mode
- Budget and savings alerts
- More budgeting and planning tools

For technical details, architecture, authentication, deployment, and the
complete development notes, see the [project overview](docs/0-Overview.md).

## License

This project is licensed under the MIT License.
