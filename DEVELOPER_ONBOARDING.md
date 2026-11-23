# NewsInsight AI — Developer Onboarding Guide

Welcome to NewsInsight AI. This guide explains how to run the application, trace its main flows, find the right files, and make changes without guessing where behavior lives.

## 1. What the app does

NewsInsight AI is a news research dashboard. A user searches recent news, chooses an article, requests an AI analysis, then opens or removes saved analyses. The backend can use demo providers for a credential-free walkthrough, or live NewsAPI and OpenAI providers when configured. MongoDB stores analyzed articles.

## 2. System map

```mermaid
flowchart LR
  User --> Browser[React + TypeScript UI]
  Browser -->|JSON over REST| API[Spring Boot API]
  API -->|search| News[NewsProvider]
  News --> DemoNews[Demo provider]
  News --> NewsAPI[NewsAPI adapter]
  API --> Extractor[ArticleExtractor]
  Extractor -->|bounded HTTP fetch| ArticleSite[Public article page]
  API --> AI[AiProvider]
  AI --> DemoAI[Demo provider]
  AI --> OpenAI[OpenAI adapter]
  API --> Mongo[(MongoDB)]
```

The browser talks only to the backend API. Provider interfaces keep demo and live integrations behind the same application boundary. Article extraction and AI analysis happen on the backend; provider secrets belong there and must never be added to frontend code.

### Article analysis sequence

```mermaid
sequenceDiagram
  actor User
  participant UI as React UI
  participant API as Spring API
  participant Extract as ArticleExtractor
  participant AI as AiProvider
  participant DB as MongoDB
  User->>UI: Select article and request analysis
  UI->>API: POST /api/v1/analyses
  API->>API: Normalize and validate public URL
  API->>DB: Look up canonical article URL
  alt Saved analysis exists
    DB-->>API: Existing analysis
  else First analysis
    API->>Extract: Fetch readable article text
    Extract-->>API: Full text or labeled fallback source
    API->>AI: Create summary and sentiment
    AI-->>API: Structured result
    API->>DB: Save analysis
    DB-->>API: Saved analysis
  end
  API-->>UI: Analysis record
  UI-->>User: Show summary and sentiment
```

## 3. Repository layout

```text
news-insight-ai/
├── backend/
│   ├── src/main/java/com/newsinsight/
│   │   ├── config/       CORS and web configuration
│   │   ├── controller/   REST routes, request validation, error responses
│   │   ├── model/        MongoDB document model
│   │   ├── repository/   MongoDB queries
│   │   └── service/      Analysis workflow, extraction, provider adapters
│   ├── src/main/resources/application.yml
│   ├── src/test/java/    Backend unit tests
│   ├── pom.xml           Java dependencies and build configuration
│   └── mvnw              Maven launcher (Maven Wrapper)
├── frontend/
│   ├── src/components/   Shared shell, article cards, analysis display
│   ├── src/pages/        Search, article, saved list, saved detail routes
│   ├── src/services/api.ts  Typed HTTP calls to the backend
│   ├── src/types.ts      Shared frontend data shapes
│   ├── package.json      Scripts and JavaScript dependencies
│   └── vite.config.ts    Frontend development and test configuration
├── docs/                 Developer and product documentation
├── docker-compose.yml    Local MongoDB + backend + frontend stack
├── .env.example          Safe configuration template (no live credentials)
└── README.md             Project overview and quick reference
```

## 4. Run it locally

### Requirements

- Java 21 or later.
- Node.js 22.12 or later and pnpm.
- MongoDB 7 or Docker Compose.
- Optional: NewsAPI and OpenAI API credentials for live integrations.

### Fastest path: Docker Compose

1. From the project root, copy `.env.example` to `.env`.
2. Leave `NEWS_PROVIDER=demo` and `AI_PROVIDER=demo` for a no-credential walkthrough. For live use, configure the matching keys in `.env`.
3. Run `docker compose up --build`.
4. Open `http://localhost:5173`. The API is at `http://localhost:8080`; Swagger UI is at `http://localhost:8080/swagger-ui.html`.

### Run services separately

1. Start MongoDB and make sure `MONGODB_URI` points to it.
2. In one terminal, from `backend/`, run `./mvnw spring-boot:run`.
3. In another terminal, from `frontend/`, run `pnpm install`, then `pnpm dev`.
4. Browse to the Vite URL shown in the terminal (normally `http://localhost:5173`).
5. If the API is at a non-default address, set `VITE_API_BASE_URL` before starting Vite. It should include `/api/v1`.

For local environment variables, see `.env.example` and the Configuration section in `README.md`. Do not commit `.env` or place backend keys in `frontend/` or any `VITE_` variable.

## 5. Explore the user journey

1. **Search** at `/`: enter a phrase and review the returned articles. Demo mode returns clearly synthetic content.
2. **Article details** at `/article/:url`: inspect metadata and start an analysis.
3. **Analysis result**: the backend returns a saved article record, including the text source label, summary, sentiment, and scores.
4. **Saved analyses** at `/saved`: search/filter saved records and open one.
5. **Saved detail** at `/saved/:id`: review the stored result or delete it after confirmation.

Frontend routing is wired in `frontend/src/main.tsx`. Data fetching is through TanStack Query and `frontend/src/services/api.ts`; page components own the page-specific UI.

## 6. Backend request map

Base path: `/api/v1`.

| Method | Endpoint | Purpose | Main implementation |
|---|---|---|---|
| `GET` | `/news/search` | Search articles with phrase, dates, and page | `controller/ApiController.java` → `NewsProvider` |
| `POST` | `/analyses` | Analyze an article or return an existing analysis | `ApiController` → `service/AnalysisService.java` |
| `GET` | `/analyses` | List saved analyses with query/filter/sort/page | `ApiController` → `AnalyzedArticleRepository` |
| `GET` | `/analyses/{id}` | Load a saved analysis | `ApiController` → repository |
| `DELETE` | `/analyses/{id}` | Delete a saved analysis | `ApiController` → repository |
| `GET` | `/actuator/health` | Basic health check | Spring Actuator |

OpenAPI documentation is available at `/v3/api-docs` while the backend is running.

## 7. Where to make common changes

| Change | Start here | Follow the data to |
|---|---|---|
| Add or adjust a screen | `frontend/src/pages/` | `frontend/src/components/`, route declaration in `main.tsx` |
| Change visual theme | `frontend/src/theme.ts` | Shared components in `frontend/src/components/` |
| Change frontend API call | `frontend/src/services/api.ts` | `frontend/src/types.ts` and corresponding backend endpoint |
| Add a backend route or validation | `backend/.../controller/ApiController.java` | Service/repository and API errors |
| Change analysis behavior | `backend/.../service/AnalysisService.java` | `ArticleExtractor`, `AiProvider`, model |
| Change news integration | `NewsProvider.java`, `NewsApiProvider.java`, `ProviderConfig.java` | Provider settings in `application.yml` |
| Change AI integration or output schema | `AiProvider.java`, `OpenAiProvider.java` | Analysis model and frontend display |
| Change stored fields or indexes | `model/AnalyzedArticle.java` | `AnalyzedArticleRepository.java`, frontend types |
| Change runtime configuration | `backend/src/main/resources/application.yml`, `.env.example` | `docker-compose.yml` |
| Change container build | `backend/Dockerfile`, `frontend/Dockerfile` | `docker-compose.yml` |

### Provider extension pattern

`NewsProvider` and `AiProvider` are the seams for external services. Add a new implementation rather than calling a provider directly from the controller. Update `ProviderConfig` to select the implementation from configuration. Preserve the demo mode so a developer can still explore the app without external credentials.

### Data shape

The backend `AnalyzedArticle` document is the persisted analysis record. Its corresponding browser type is in `frontend/src/types.ts`. When a response field changes, update both sides and the component that reads it. Keep article source quality explicit (`FULL_ARTICLE`, `DESCRIPTION_ONLY`, or `METADATA`) so users can tell what the analysis was based on.

## 8. Configuration and safety notes

The primary configuration is in `backend/src/main/resources/application.yml`; environment variables override defaults. `.env.example` lists the supported variables. Defaults select demo news and AI providers and use a local MongoDB database.

Article fetching is intentionally bounded and validates public HTTP/HTTPS addresses. Do not remove URL checks, response size/time limits, or the low-confidence source labels as part of unrelated changes. Article text is untrusted input to the AI provider; keep it separated from instructions and preserve schema validation on returned output.

## 9. Build and verify changes

Run checks from the relevant service directories:

```sh
cd backend
./mvnw test
./mvnw package
```

```sh
cd frontend
pnpm test
pnpm build
```

The backend unit tests cover URL validation/canonicalization, reuse of saved analysis, and concurrent duplicate requests. The frontend test covers search input and rendering results. These checks do not require live API keys. Full provider and MongoDB integration behavior needs corresponding services and credentials; Docker-based end-to-end execution requires Docker.

## 10. Troubleshooting

- **Search provider unavailable:** use `NEWS_PROVIDER=demo`, or configure `NEWS_PROVIDER=newsapi` and `NEWS_API_KEY`.
- **AI unavailable:** use `AI_PROVIDER=demo`, or configure `AI_PROVIDER=openai`, `OPENAI_API_KEY`, and a model supporting the structured output request.
- **MongoDB connection error:** check that MongoDB is running and that `MONGODB_URI` is reachable from the process. Under Compose, the backend uses the `mongo` service name.
- **CORS/browser error:** add the exact browser origin to `CORS_ALLOWED_ORIGINS`.
- **Analysis has limited source text:** a publisher may block automated fetching or require a subscription. The source label tells whether full text or a fallback was used.
- **Frontend calls the wrong API:** check `VITE_API_BASE_URL`; it must point to the backend API root and include `/api/v1`.

## 11. Current boundaries

- Demo results are synthetic and should not be treated as reporting or real analysis.
- Article extraction cannot bypass paywalls, scripts, or anti-bot protections.
- Duplicate analysis locking is per backend process. Multiple backend instances can still make simultaneous provider calls for one URL, although MongoDB's unique URL index prevents duplicate saved records.
- Saved analyses currently display the first page of results in the UI.
- Docker Compose and full end-to-end behavior depend on Docker being installed and running.

## 12. Suggested first changes

A new developer can start with these low-risk exercises:

1. Run the app in demo mode and trace one search from `SearchPage.tsx` through `api.ts` to `ApiController` and `NewsProvider`.
2. Adjust a visual component such as `ArticleCard.tsx` and verify the frontend build.
3. Change a validation message or add a small API behavior, then add/update a backend unit test.
4. Follow an analysis through `AnalysisService` and inspect how source labeling is displayed in `AnalysisView.tsx`.

Keep changes focused across the UI, shared API/data contract, backend behavior, and tests whenever a feature crosses those boundaries.
