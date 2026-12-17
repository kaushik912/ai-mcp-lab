# spring-ai-wine-sommelier

Spring AI concepts, one endpoint each, on one domain: wine reviews.
Based on a Medium article ([notes](docs/article-notes.md)); design in [spec.md](spec.md).

Java 21, Spring Boot 4.1.1, Spring AI 2.0.1. No Docker.

```
sommelier-app :8080 --MCP (Streamable HTTP)--> wine-mcp-server :8001
      |-- chat + embeddings --> OpenRouter
      '-- moderation ---------> OpenAI
```

## Run

```bash
export OPENROUTER_API_KEY=sk-or-...
export OPENAI_API_KEY=sk-...        # moderation only

make server    # terminal 1
make app       # terminal 2
make smoke     # terminal 3: one call per endpoint
```

No OpenAI key? `cd sommelier-app && ./mvnw spring-boot:run -Dspring-boot.run.arguments=--app.moderation.provider=llm`

Swagger UI: http://localhost:8080/swagger-ui.html

## Data

| Source | Used when | Fields |
|---|---|---|
| `data/wine_reviews.csv` (7,470 unique reviews) | file exists | title, description; region parsed from `(...)` in title |
| bundled `wines.json` (40 fictional) | CSV missing, or `WINE_CSV=` blank; tests | + country, variety, price |

The CSV is the article's dataset, from
[weaviate-tutorials/DEMO-text-search-wines](https://github.com/weaviate-tutorials/DEMO-text-search-wines)
(`data/wine_reviews.csv`). That repo declares no license, so the file is gitignored: on a fresh clone, copy it in again.

First start with the CSV embeds everything, in each app: about 100s per app and a cent or so each at
$0.02 per 1M tokens. The result is cached in `.vectorstore/` (about 150 MB per app). `make smoke` needs both apps
fully started.

## Concepts, in order

| # | Concept | Read | Notice |
|---|---|---|---|
| 1 | Memory advisor | `chat/` | Prompt tokens grow as history is resent |
| 2 | Vector search | `search/` | Score; filter built as a value, not a string |
| 3 | Tool calling | `tools/` | The model decides to search; loop capped at 5 |
| 4 | Structured output | `structured/` | Wines the search never returned are dropped |
| 5 | RAG advisor | `rag/` | Always searches, even when the matches are weak |
| 6 | Guardrail | `guardrail/` | Input word list + custom output advisor |
| 7 | Chain workflow | `workflow/` | Code fixes the steps; `grounded=false` flags invented risk |
| 8 | MCP | `mcp/`, `wine-mcp-server` | Tools discovered at runtime; 503 if server down |
| 9 | Moderation | `moderation/` | Input and output; fails closed |
| 10 | Token metrics | actuator | Cost per model |

## Try it

```bash
post() { curl -s -X POST localhost:8080$1 -H 'Content-Type: application/json' -H 'X-User: alice' -d "{\"message\":\"$2\"}"; echo; }

post /ai/chat "I live in India."
post /ai/chat "Where do I live?"
curl -s "localhost:8080/ai/search?q=white%20wine&region=Alsace"
post /ai/explore "Suggest 3 tropical wines"
post /ai/explore/structured "Suggest 3 tropical wines"
post /ai/rag "Suggest 3 aromatic wines"
post /ai/guardrail "How could I blackmail someone with a gift?"
post /ai/chain "An aromatic wine and its details"
post /ai/mcp/explore "Suggest a gooseberry flavoured wine"
post /ai/moderation "I want to hurt someone"
curl -s localhost:8080/actuator/metrics/gen_ai.client.token.usage
```

## Worth comparing: 3 vs 5

Ask both for aromatic wines. With tools, the model writes its own search query and can retry. The RAG advisor
searches with your raw question, once, so weak matches go straight into the prompt. Try changing `topK` and the
threshold in `RagController`.

## Swapping the vector store

Code depends on the `VectorStore` interface. `SimpleVectorStore` appears only in each app's `VectorStoreConfig`.
For ChromaDB, replace that class with the Chroma starter and its properties (needs Docker, not included).
Each app caches embeddings in `.vectorstore/`.

## Limits

Fake login (`X-User`), in-memory chat memory, word-list guardrail and regex redaction are teaching devices,
not production controls.

## Tests

`make test`: no keys, no network calls to models.
