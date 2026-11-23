# NewsInsight AI

NewsInsight AI is a small news intelligence dashboard. Search recent coverage, inspect article metadata, generate a source-grounded summary and tone analysis, and revisit saved analyses stored in MongoDB.

## Features

- News search by phrase with publication date, pagination, source, author, description, and image metadata.
- Article text extraction with JavaScript disabled, HTML cleanup, timeout and size limits, and private-network address checks. If readable full text is unavailable, the stored result clearly identifies description-only or metadata-only source material.
- Structured OpenAI summary and sentiment output, validated before storage. The prompt treats article text as untrusted data and instructs the model to ignore embedded instructions.
- MongoDB persistence with a unique canonical article URL index, duplicate lookup, and an in-process per-URL lock to avoid duplicate AI calls in one backend instance.
- Search, sentiment filter, sort, pagination, view, and confirmed deletion for saved analyses.
- Demo providers for exploring the application without external credentials. Demo results are labeled synthetic and are never presented as real article analysis.

## Technology and structure

- Frontend: React, TypeScript, Vite, Material UI, React Router, TanStack Query, Axios.
- Backend: Java 21, Spring Boot 3.5.16, Spring Web, Validation, Data MongoDB, Actuator, Springdoc, Jsoup.
- Storage: MongoDB.

```text
news-insight-ai/
├── backend/       Spring Boot REST API and MongoDB persistence
├── frontend/      React dashboard
├── docker-compose.yml
└── .env.example
```

```mermaid
flowchart LR
  U[User] --> UI[React dashboard]
  UI -->|REST / JSON| API[Spring Boot API]
  API --> DB[(MongoDB)]
  API --> NEWS[NewsAPI adapter]
  API --> EXT[Safe article text extractor]
  API --> AI[OpenAI adapter]
  NEWS --> API
  EXT --> API
  AI --> API
```

## Prerequisites

- Java 21 or later (the Maven compiler targets Java 21).
- Maven 3.9+.
- Node.js 22.12+ and pnpm or npm.
- MongoDB 7+ for a local run, or Docker Compose.
- NewsAPI and OpenAI credentials for live integrations. Both can remain unset in demo mode.

## Configuration

Copy `.env.example` to `.env` for Docker Compose. For running services directly, export the same values in the shell that starts each service.

| Variable | Purpose | Default |
|---|---|---|
| `NEWS_PROVIDER` | `demo` or `newsapi` | `demo` |
| `NEWS_API_KEY` | NewsAPI.org key | empty |
| `NEWS_API_BASE_URL` | NewsAPI base URL | `https://newsapi.org/v2` |
| `AI_PROVIDER` | `demo` or `openai` | `demo` |
| `OPENAI_API_KEY` | OpenAI API key | empty |
| `OPENAI_MODEL` | OpenAI model supporting structured output | `gpt-4o-mini` |
| `OPENAI_BASE_URL` | OpenAI API base URL | `https://api.openai.com/v1` |
| `MONGODB_URI` | MongoDB connection URI | `mongodb://localhost:27017/news_insight` |
| `MONGODB_DATABASE` | MongoDB database name | `news_insight` |
| `BACKEND_PORT` | Backend host port | `8080` |
| `FRONTEND_PORT` | Frontend host port | `5173` |
| `CORS_ALLOWED_ORIGINS` | Comma-separated browser origins | `http://localhost:5173` |
| `ARTICLE_MAX_CHARS` | Maximum extracted text stored/sent to AI | `16000` |
| `ARTICLE_FETCH_TIMEOUT_MS` | Article-fetch timeout | `8000` |

Get credentials from [NewsAPI](https://newsapi.org/register) and the [OpenAI API platform](https://platform.openai.com/api-keys). Never put either key in frontend configuration or commit `.env`.

## Run with Docker Compose

```sh
cp .env.example .env
# Edit .env and set NEWS_PROVIDER=newsapi / NEWS_API_KEY and AI_PROVIDER=openai / OPENAI_API_KEY for live services.
docker compose up --build
```

Open `http://localhost:5173`. The backend listens on `http://localhost:8080`; MongoDB data is retained in the `mongo_data` volume. With provider modes left at `demo`, search returns a single explicitly synthetic example and the saved analysis is explicitly labeled as demo output.

## Run locally

Start MongoDB, then in separate terminals:

```sh
cd backend
./mvnw spring-boot:run
```

```sh
cd frontend
pnpm install
pnpm dev
```

Set environment variables before starting the backend. Set `VITE_API_BASE_URL` before starting the Vite server only if the API is not at `http://localhost:8080/api/v1`.

## REST API

The base path is `/api/v1`.

| Method | Path | Purpose |
|---|---|---|
| `GET` | `/news/search?q=climate&page=0&pageSize=10&from=2026-01-01T00:00:00Z` | Search recent articles |
| `POST` | `/analyses` | Analyze or retrieve an existing article analysis |
| `GET` | `/analyses?q=climate&sentiment=NEUTRAL&page=0&pageSize=10&sort=analyzedAt` | Browse saved analyses |
| `GET` | `/analyses/{id}` | Retrieve one analysis |
| `DELETE` | `/analyses/{id}` | Delete a saved analysis |
| `GET` | `/actuator/health` | Health check |

Swagger UI is at `http://localhost:8080/swagger-ui.html`; the OpenAPI document is at `/v3/api-docs`.

Example analysis request:

```sh
curl -X POST http://localhost:8080/api/v1/analyses \
  -H 'Content-Type: application/json' \
  -d '{"articleUrl":"https://example.org/article","title":"Example headline","description":"A short description","source":"Example News","publishedAt":"2026-11-18T08:00:00Z"}'
```

The response contains the saved article, `contentSource` (`FULL_ARTICLE`, `DESCRIPTION_ONLY`, or `METADATA`), `summary`, and `sentiment` with confidence and three scores. Repeating a request for the same normalized URL returns the existing document.

## Tests and build

```sh
cd backend && ./mvnw test && ./mvnw package
cd frontend && pnpm test && pnpm build
```

Backend tests cover URL normalization and rejection, saved-result reuse, and concurrent duplicate requests. Frontend tests cover required search input and rendering of search results. Tests do not require live news or AI credentials. Integration tests against real MongoDB and provider sandboxes are not included.

## Known limitations

- Demo news and analysis are synthetic and only intended to let the UI be explored.
- Article extraction cannot bypass paywalls, scripts, or anti-bot restrictions. In those cases, analysis falls back to the supplied description; the frontend labels that limitation.
- Duplicate-call locking is in-process. In a multi-instance deployment, MongoDB uniqueness prevents duplicate documents but does not prevent two instances from spending on simultaneous AI calls.
- Browser UI pagination is implemented for news results; saved analyses show the first page of 20 entries.
- Docker Compose and full end-to-end execution require Docker, which is separate from the Java and Node build tools.

## Troubleshooting

- **News search says provider unavailable:** use `NEWS_PROVIDER=demo` or set `NEWS_PROVIDER=newsapi` and `NEWS_API_KEY`.
- **Analysis says AI is unavailable:** use `AI_PROVIDER=demo` or set `AI_PROVIDER=openai`, `OPENAI_API_KEY`, and a model that supports JSON schema output.
- **MongoDB connection refused:** start MongoDB and check `MONGODB_URI`. Compose uses the `mongo` service hostname internally.
- **Browser CORS error:** include the browser origin in `CORS_ALLOWED_ORIGINS`.
- **Analysis has limited source text:** the site may block extraction or contain a paywall; the analysis explicitly indicates its source.
