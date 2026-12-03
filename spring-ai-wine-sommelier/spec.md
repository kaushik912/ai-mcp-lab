# Spec: spring-ai-wine-sommelier

Status: **built** (smoke run passed with `provider=llm`; OpenAI moderation path not yet run live). Ideas: [docs/article-notes.md](docs/article-notes.md).

## Goal

Rebuild the article as a runnable learning project: one domain (wine), one concept per endpoint, each step building on the previous.

Non-goals: UI, real auth, Langfuse, multimodal, Ollama/Sarvam, cloud deploy.

## Stack

| Item | Choice |
|---|---|
| Java / build | 21 / Maven (wrapper) |
| Framework | Spring Boot 4.1.1, Spring AI 2.0.1 |
| LLM | OpenRouter, `deepseek/deepseek-v4.1-flash` |
| Moderation | OpenAI `omni-moderation-latest` (default, `OPENAI_API_KEY`); alternative LLM classifier on `qwen/qwen3.7-flash` via OpenRouter |
| Embeddings | `openai/text-embedding-3-small` |
| Vector store | `SimpleVectorStore`, saved to a local file to avoid re-embedding. No Docker |
| API docs | springdoc Swagger UI |

## Layout

```
spring-ai-wine-sommelier/
  README.md, Makefile, spec.md, docs/
  wine-mcp-server/   # :8001, owns its own copy of the data + vector store
  sommelier-app/     # :8080, one package per concept
    chat/ search/ tools/ structured/ rag/ guardrail/ workflow/ mcp/ moderation/ common/
```

Two independent Maven projects (same style as `spring-ai-mcp-demo`).

## Data

- Primary: `data/wine_reviews.csv`, the article's dataset (`title, description`; 7,470 unique). Local only, gitignored (source repo has no license). Region parsed from `(...)` in the title.
- Fallback and tests: bundled `wines.json`, 40 fictional reviews with `title, description, region, country, variety, price`.
- Embedded in batches of 200 (`SimpleVectorStore` alone sends one request per document), cached in `.vectorstore/`.

## Endpoints

User comes from an `X-User` header (fake login). Conversation id = `user:sessionId`.

| # | Endpoint | Concept | Behaviour |
|---|---|---|---|
| 1 | `POST /ai/chat` | Memory advisor | Window of 5 messages; returns answer + token usage |
| 2 | `GET /ai/search` | Vector search | `q`, optional `region`, `topK` (1-10), threshold; returns title, score |
| 3 | `POST /ai/explore` | Tool calling | `wineSearch` tool; tool calls capped at 5 |
| 4 | `POST /ai/explore/structured` | Structured output | Record `WineDetails(List<Wine>)`; titles not returned by search are dropped |
| 5 | `POST /ai/rag` | `QuestionAnswerAdvisor` | Context includes titles; returns sources; threshold set |
| 6 | `POST /ai/guardrail` | `SafeGuardAdvisor` + output guard | Input block list; custom `CallAdvisor` redacts phone/email in output |
| 7 | `POST /ai/chain` | Chain workflow | 3 steps, returns each step's output; step 2 marked ungrounded |
| 8 | `POST /ai/mcp/explore` | MCP client | Uses `WineSearch` from server; 30s timeout; 503 with clear message if server down |
| 9 | `POST /ai/moderation` | Moderation | Check input and output; flagged -> 403 with category names; provider error (incl. 429) or missing key -> 503, never passes through. Switch with `app.moderation.provider=openai\|llm` |
| 10 | `GET /actuator/metrics/gen_ai.client.token.usage` | Observability | Plus `SimpleLoggerAdvisor` at debug |

## MCP server

- `spring-ai-starter-mcp-server-webmvc`, `spring.ai.mcp.server.protocol=STREAMABLE` (default is deprecated SSE).
- One read-only tool: `WineSearch(query, topK)`, topK capped.
- App must start even when the server is down.

## Rules

- Code to the `VectorStore` interface; the concrete store appears only in one `@Configuration` class per app, so ChromaDB can be swapped in later.
- Model never sets identity or conversation id.
- Retrieved text and user text are data, not instructions.
- Input limits: message <= 1000 chars.
- Keys from env only, never logged: `OPENROUTER_API_KEY` (chat, embeddings), `OPENAI_API_KEY` (moderation only, separate base URL).
- App starts without `OPENAI_API_KEY`; only `/ai/moderation` is affected.

## Tests

| Layer | LLM? | Covers |
|---|---|---|
| Unit | No | Filter building, title check, output redaction, moderation fail-closed, chain wiring (stub model) |
| Web slice | No (stubbed) | Status codes, validation, conversation id derivation |
| Smoke (`make smoke`) | Yes, only if key set | One curl per endpoint |

## Build phases

1. Scaffold both projects, data, ingest, `/ai/search`.
2. Chat, tools, structured, RAG.
3. Guardrail, chain, moderation.
4. MCP server + client.
5. README (concept table, curls), Bruno or `curls.md`, final verification.

## Done when

- `mvn test` passes in both projects without a key.
- `make smoke` passes with a key.
- README lets a reader walk concepts 1-10 in order.

## Open questions (defaults chosen)

1. **ChromaDB** like the article? Default: no. Could be an optional profile later (needs Docker).
2. **Moderation**: decided. OpenAI moderation by default (key tested: HTTP 200), LLM classifier as alternative.
3. **Overlap** with `spring-ai-basics` (memory, RAG, tools): kept, so the article reads end to end.

## To verify during build

- Artifact providing `QuestionAnswerAdvisor` in 2.0.1.
- MCP client Streamable HTTP property names.
- Embeddings work through OpenRouter at startup.
- Property names to give the moderation model its own key and base URL.
