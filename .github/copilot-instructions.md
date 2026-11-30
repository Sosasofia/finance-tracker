# Copilot Instructions for FinanceTracker

## Build, test, and lint

The repository contains a .NET 10 backend and an Angular 22 client. Run commands from the repository root unless a working directory is shown.

### Backend

```powershell
dotnet restore
dotnet build FinanceTracker.sln --configuration Release
dotnet format .\FinanceTracker.sln --verify-no-changes --verbosity diagnostic
dotnet test tests\FinanceTracker.Test\FinanceTracker.Test.csproj
```

Run one xUnit test with a fully qualified name filter:

```powershell
dotnet test tests\FinanceTracker.Test\FinanceTracker.Test.csproj --filter "FullyQualifiedName~TransactionControllerTests.CreateTransaction_ReturnsCreatedAtAction_WhenCommandIsValid"
```

The test project is `tests\FinanceTracker.Test` and contains controller and application-feature tests using xUnit and Moq.

### Frontend

The CI workflow runs lint and headless tests. A production build and Prettier check are also available locally but are not currently CI checks.

```powershell
cd frontend
npm ci
npm run lint
npm run test -- --watch=false --browsers=ChromeHeadless
npm run build
npm run format:check
```

Other useful client scripts are `npm start`, `npm run format`, and `npm run format:check`. Run a single Angular/Karma spec by passing its path to Angular CLI:

```powershell
npm test -- --watch=false --browsers=ChromeHeadless --include=src/app/core/auth/auth.service.spec.ts
```

The CI workflow runs backend formatting, Release build, and tests, then frontend lint and headless tests. It currently requests the .NET 8 SDK even though the backend targets .NET 10; use a .NET 10 SDK locally, and treat that CI SDK setting as stale. The deployment workflow builds and publishes only `backend\FinanceTracker.Server`.

### Local services and configuration

The root `docker-compose.yml` starts Kafka, Kafka UI, PostgreSQL for the card service, Azurite, Aspire Dashboard, and Jenkins; the card-service container is behind the `apps` profile. The main backend uses SQL Server, and Compose does not provide its database. Configure `ConnectionStrings:FinanceDB` for an available SQL Server before running the backend.

Use `frontend\.env` based on `frontend\.env.example` for client build settings (`NG_APP_API_URL`, `NG_APP_CARD_SERVICE_URL`, and `NG_APP_GOOGLE_CLIENT_ID`). The production environment file is generated from these values during the frontend build. Configure backend settings through .NET user secrets or environment variables, including `Jwt:Key`, `Jwt:Issuer`, `Authentication:Google:ClientId`, `ConnectionStrings:FinanceDB`, `AzureDesign:DocumentIntelligence:Endpoint`, and Blob Storage settings. Document Intelligence uses Azure CLI credentials in development and managed identity outside development. Do not put credentials or tokens in committed configuration.

## Architecture

- `backend\FinanceTracker.Domain` is the dependency-free core. It contains entities, value objects, enums, domain interfaces, and domain exceptions. Domain entities enforce invariants through methods rather than exposing public setters; `Money` is the transaction amount value object.
- `backend\FinanceTracker.Application` implements use cases by feature. Commands and queries use the application's own request/handler contracts and are normally organized as `Features\<Feature>\Commands` or `Queries`, with a request record, handler, and validators/models as needed. `IRequestDispatcher` dispatches requests and applies registered decorators such as validation and OpenTelemetry. Application code depends on domain abstractions and service interfaces, not infrastructure implementations; do not add MediatR.
- `backend\FinanceTracker.Infrastructure` supplies EF Core persistence, repositories, migrations, authentication/JWT and Google integration, file generation, and Azure receipt scanning. Register implementations in `InfrastructureDependencyInjection`.
- `backend\FinanceTracker.Server` is the HTTP composition root. Controllers authenticate the request, obtain the current user ID, enrich commands/queries, and delegate through `IRequestDispatcher`; they should not contain business rules or direct database access. `Program.cs` wires CORS, authentication, rate limiting, exception handling, Swagger, and controllers.
- `frontend\src\app` is the Angular presentation layer. Routes lazy-load feature components under the authenticated `MainLayoutComponent`; shared/core services call the API and cross-cutting HTTP behavior is registered through `CoreModule`.
- `TransactionStore` is a root-provided NgRx Signal Store for transaction state, loading/error state, and derived totals. Keep server operations in services/store methods and keep components focused on UI orchestration.
- The normal request path is: Angular component/store -> Angular service/HTTP interceptor -> authorized API controller -> current-user service + application request -> `IRequestDispatcher` decorators -> application handler -> domain entity/repository -> EF Core database. `GlobalExceptionHandler` maps validation, domain, authorization, not-found, and external-service failures to problem-details responses.

## Repository-specific conventions

- Preserve the feature-by-use-case layout in Application. Add a command/query record, handler, and validator beside related use cases rather than adding a generic service method or putting business logic in a controller.
- Controllers use `ICurrentUserService.UserId()` and pass the authenticated user ID into application requests. Handlers and repositories must scope reads and writes by that user ID; do not trust a user ID supplied by the browser.
- Request validation runs through the `ValidationBehavior<,>` decorator and FluentValidation validators discovered from the Application assembly. Add request validation to the feature instead of duplicating checks in controllers.
- Map business failures to the existing exception types (`ValidationException`, domain exceptions, `NotFoundException`, `ForbiddenAccessException`, or `UnauthorizedAccessException`) so `GlobalExceptionHandler` preserves the API error shape.
- Transactions are soft-deleted: normal reads exclude deleted rows through EF query filters, while restore uses a repository method that calls `IgnoreQueryFilters()`. Preserve this distinction when changing transaction queries or delete/restore behavior.
- Repository methods should use EF Core async APIs and accept/pass through `CancellationToken`. Use `AsNoTracking()` for read-only projections where the existing repository pattern does so.
- Keep domain state changes inside entity methods such as `ChangeAmount`, `ChangeDate`, `AssignCategory`, `SoftDelete`, and `Restore`; do not bypass invariants by setting persistence properties directly.
- Backend JSON uses camelCase and string enum values. API routes are under `/api`, and protected resource controllers use `[Authorize]` plus the configured rate-limit policy.
- Angular API URLs come from `frontend\src\environments\environment*.ts`; use those values rather than hardcoding endpoints. The API sets the JWT in a secure, HTTP-only `auth_token` cookie; the credentials interceptor sends cookies with API requests using `withCredentials`. Do not read or store the token in browser JavaScript.
- Angular features use standalone, lazy-loaded components. `CoreModule` is imported once through `app.config.ts` to register auth services and HTTP interceptors. Constructor injection is allowed by the ESLint configuration.
- Follow the existing Angular selector conventions: `app-` plus kebab-case for components and `app` plus camelCase for directives. Keep formatting compatible with the repository Prettier configuration.
- When changing API contracts, update the corresponding Angular model/service and `docs\2-API_Documentation.md`; when changing setup or required settings, update `docs\3-Setup.md`. Add detailed feature or implementation reports under `docs\features\` and link them from `docs\README.md`.
