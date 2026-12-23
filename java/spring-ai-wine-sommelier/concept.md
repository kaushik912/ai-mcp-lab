# Wine Sommelier: Spring AI Concept Guide

*One domain (wine reviews), ten Spring AI concepts, one endpoint each. Read it as a guided tour: every stop adds one idea.*

---

## 1. What is this?

A **teaching app**. It isn't one product with one flow; it's a menu of small endpoints, each showing a single Spring AI concept on the same wine-review data. Putting neighbouring endpoints side by side makes the trade-offs obvious, for example tool calling versus RAG.

```
 curl / Swagger ─► sommelier-app :8080 ──MCP──► wine-mcp-server :8001
                     │   │                       (the same search, as a service)
                     │   └─ chat + embeddings ─► OpenRouter
                     └───── moderation ───────► OpenAI (or a small LLM instead)
```

- **sommelier-app** holds every concept endpoint (`/ai/...`).
- **wine-mcp-server** is a tiny separate app that publishes wine search as an MCP tool.
- **Data:** 7,470 real reviews if the CSV is present, otherwise 40 bundled fictional wines. Embedded once and cached on disk.

The recurring theme is **the model suggests, code decides.** Many endpoints add a small piece of plain Java that checks, filters or fixes what the model said.

**Files:** [`README.md`](README.md), [`spec.md`](spec.md), [`SommelierApplication.java`](sommelier-app/src/main/java/com/example/sommelier/SommelierApplication.java), [`WineSearchTools.java`](wine-mcp-server/src/main/java/com/example/wineserver/WineSearchTools.java), [`wines.json`](sommelier-app/src/main/resources/wines.json)

---

## 2. The ten concepts at a glance

| # | Endpoint | Concept | The lesson in one line | Code |
|---|---|---|---|---|
| 1 | `/ai/chat` | Memory advisor | The LLM is stateless; history is resent every call, so tokens grow | [`ChatController.java`](sommelier-app/src/main/java/com/example/sommelier/chat/ChatController.java) |
| 2 | `/ai/search` | Vector search | Search by meaning, with a safe metadata filter and no LLM | [`SearchController.java`](sommelier-app/src/main/java/com/example/sommelier/search/SearchController.java), [`WineSearch.java`](sommelier-app/src/main/java/com/example/sommelier/search/WineSearch.java) |
| 3 | `/ai/explore` | Tool calling | The model decides *when* and *what* to search | [`ExploreController.java`](sommelier-app/src/main/java/com/example/sommelier/tools/ExploreController.java), [`WineSearchTool.java`](sommelier-app/src/main/java/com/example/sommelier/tools/WineSearchTool.java) |
| 4 | `/ai/explore/structured` | Structured output | You get a typed object back, and wines the search never returned are dropped | [`WineDetails.java`](sommelier-app/src/main/java/com/example/sommelier/structured/WineDetails.java) |
| 5 | `/ai/rag` | RAG advisor | Always searches first, even when matches are weak | [`RagController.java`](sommelier-app/src/main/java/com/example/sommelier/rag/RagController.java) |
| 6 | `/ai/guardrail` | Guardrail advisors | Word list on the way in, redaction on the way out | [`GuardrailController.java`](sommelier-app/src/main/java/com/example/sommelier/guardrail/GuardrailController.java), [`OutputRedactionAdvisor.java`](sommelier-app/src/main/java/com/example/sommelier/guardrail/OutputRedactionAdvisor.java) |
| 7 | `/ai/chain` | Chain workflow | Code fixes the steps and flags what isn't grounded in data | [`ChainWorkflow.java`](sommelier-app/src/main/java/com/example/sommelier/workflow/ChainWorkflow.java) |
| 8 | `/ai/mcp/explore` | MCP client | Tools are discovered at runtime from another service | [`McpExploreController.java`](sommelier-app/src/main/java/com/example/sommelier/mcp/McpExploreController.java) |
| 9 | `/ai/moderation` | Moderation | Check input *and* output, and fail closed | [`ModerationController.java`](sommelier-app/src/main/java/com/example/sommelier/moderation/ModerationController.java), [`ContentModerator.java`](sommelier-app/src/main/java/com/example/sommelier/moderation/ContentModerator.java) |
| 10 | actuator metrics | Token metrics | See what each model costs | [`application.yml`](sommelier-app/src/main/resources/application.yml) |

---

## 3. The vocabulary

| Term | Plain words |
|---|---|
| **`ChatClient`** | The fluent way to talk to the model, built once per controller with a system prompt and advisors |
| **Advisor** | An interceptor around the model call. It can change the request or response, or stop the call entirely |
| **Memory advisor** | Stores the conversation and prepends the last few messages to each prompt |
| **RAG advisor** | Searches the vector store with your question and injects the hits into the prompt |
| **Safeguard advisor** | Blocks a request containing listed words, returning a fixed refusal *without calling the model* |
| **Vector store** | Holds text with its embedding so "similar meaning" becomes "nearby numbers". The app depends on the interface, so the store can be swapped |
| **Embedding model** | Turns text into those numbers |
| **`@Tool`** | Marks a Java method the model may ask to run; Spring AI describes it to the model from its signature |
| **`.entity(...)`** | Asks for JSON and maps it onto a Java record |
| **MCP** | A standard for a separate service to publish tools that any client's model can discover and call |
| **Moderation model** | A purpose-built classifier for "is this harmful?", separate from the chat model |

**Files:** [`ChatController.java`](sommelier-app/src/main/java/com/example/sommelier/chat/ChatController.java), [`WineSearchTool.java`](sommelier-app/src/main/java/com/example/sommelier/tools/WineSearchTool.java), [`WineDetails.java`](sommelier-app/src/main/java/com/example/sommelier/structured/WineDetails.java), [`VectorStoreConfig.java`](sommelier-app/src/main/java/com/example/sommelier/search/VectorStoreConfig.java), [`ContentModerator.java`](sommelier-app/src/main/java/com/example/sommelier/moderation/ContentModerator.java)

---

## 4. The ten concepts, one at a time

### 1. Memory (`/ai/chat`)
The model forgets everything between calls. The memory advisor fakes continuity by resending the last 5 messages. Ask "I live in India", then "Where do I live?" and it answers, but each turn costs more prompt tokens because the history is paid for again. The conversation id is built on the **server** from the user and session (a fake login header stands in for real security), so one user can never reach another's history.

**Files:** [`ChatController.java`](sommelier-app/src/main/java/com/example/sommelier/chat/ChatController.java), [`ConversationIds.java`](sommelier-app/src/main/java/com/example/sommelier/common/ConversationIds.java), [`ChatRequest.java`](sommelier-app/src/main/java/com/example/sommelier/common/ChatRequest.java), [`WebTest.java`](sommelier-app/src/test/java/com/example/sommelier/WebTest.java)

### 2. Vector search (`/ai/search`)
No LLM at all, just embeddings. Your query becomes a vector and the closest wine reviews come back with a similarity score. An optional region filter is built as a structured expression, so a hostile region string stays a plain value and can never be parsed as filter syntax. The result count and threshold are clamped to sane ranges.

**Files:** [`SearchController.java`](sommelier-app/src/main/java/com/example/sommelier/search/SearchController.java), [`WineSearch.java`](sommelier-app/src/main/java/com/example/sommelier/search/WineSearch.java), [`WineSearchTest.java`](sommelier-app/src/test/java/com/example/sommelier/search/WineSearchTest.java)

### 3. Tool calling (`/ai/explore`)
The model is given a search tool and decides for itself to use it. It writes its own search query and can refine and search again. A fresh tool object is created per request, which quietly records which wines the model was actually shown. That sets up the next stop.

**Files:** [`ExploreController.java`](sommelier-app/src/main/java/com/example/sommelier/tools/ExploreController.java), [`WineSearchTool.java`](sommelier-app/src/main/java/com/example/sommelier/tools/WineSearchTool.java)

### 4. Structured output (`/ai/explore/structured`)
Spring AI asks for JSON and maps it to a typed record. But typed isn't trustworthy: the model may invent a wine with a plausible title. So code compares every suggested title against what the tool actually returned and drops anything unknown. The model suggests; code decides.

**Files:** [`ExploreController.java`](sommelier-app/src/main/java/com/example/sommelier/tools/ExploreController.java), [`WineDetails.java`](sommelier-app/src/main/java/com/example/sommelier/structured/WineDetails.java), [`UnitTest.java`](sommelier-app/src/test/java/com/example/sommelier/UnitTest.java)

### 5. RAG advisor (`/ai/rag`)
The advisor *always* searches with your raw question, injects the top matches and makes one model call. Compare with tool calling:

| | Tool calling | RAG advisor |
|---|---|---|
| Who decides to search? | The model | Automatic, every time |
| Search query | Written by the model, can be refined | Your raw question, once |
| Model calls | Two or more | One |
| Weak match? | The model can retry | It goes into the prompt anyway |

Try changing the match count and similarity threshold in `RagController` and watch answers change.

**Files:** [`RagController.java`](sommelier-app/src/main/java/com/example/sommelier/rag/RagController.java)

### 6. Guardrails (`/ai/guardrail`)
Two advisors in a chain. The built-in one checks the **input** against a word list and, on a hit, returns a refusal without ever calling the model. The built-in one doesn't guard the output, so a **custom advisor** was written to redact emails and phone numbers from the reply. It keeps years and prices like "2018" and "1200" intact. A word list and regex are teaching devices, not production safety.

**Files:** [`GuardrailController.java`](sommelier-app/src/main/java/com/example/sommelier/guardrail/GuardrailController.java), [`OutputRedactionAdvisor.java`](sommelier-app/src/main/java/com/example/sommelier/guardrail/OutputRedactionAdvisor.java), [`RedactionTest.java`](sommelier-app/src/test/java/com/example/sommelier/guardrail/RedactionTest.java), [`WebTest.java`](sommelier-app/src/test/java/com/example/sommelier/WebTest.java)

### 7. Chain workflow (`/ai/chain`)
Instead of letting the model plan, code fixes the sequence: search the cellar, extract matching wines, add region background, summarise. Each step's output feeds the next, and each step is labelled `grounded` or not: the region step uses the model's own knowledge, so it is honestly flagged as not grounded in your data. No memory is used, so each step sees only what the code passes in.

**Files:** [`ChainController.java`](sommelier-app/src/main/java/com/example/sommelier/workflow/ChainController.java), [`ChainWorkflow.java`](sommelier-app/src/main/java/com/example/sommelier/workflow/ChainWorkflow.java), [`ChainWorkflowTest.java`](sommelier-app/src/test/java/com/example/sommelier/workflow/ChainWorkflowTest.java)

### 8. MCP (`/ai/mcp/explore` and `wine-mcp-server`)
The same search, now behind a protocol. The client asks the server what tools it has at runtime, and the tool's **description** is what the model reads to decide to call it. The app boots even if the MCP server is down and fails only when you use the endpoint, with a clear 503.

**Files:** [`McpExploreController.java`](sommelier-app/src/main/java/com/example/sommelier/mcp/McpExploreController.java), [`WineSearchTools.java`](wine-mcp-server/src/main/java/com/example/wineserver/WineSearchTools.java), [`application.yml`](sommelier-app/src/main/resources/application.yml), [`WebTest.java`](sommelier-app/src/test/java/com/example/sommelier/WebTest.java)

### 9. Moderation (`/ai/moderation`)
Check the user's message; if flagged, reject before the model is called. Otherwise get an answer and check *that* too, because a harmless question can still get a harmful reply. If the moderator can't deliver a verdict (missing key, rate limit, bad reply), the request is **rejected, never assumed safe**. That's "failing closed". Two moderators share one interface: OpenAI's purpose-built moderation model (default) or a small chat model acting as a classifier (weaker). The OpenAI moderator is built by hand with its **own key**, so the OpenRouter key never goes to OpenAI.

**Files:** [`ModerationController.java`](sommelier-app/src/main/java/com/example/sommelier/moderation/ModerationController.java), [`ContentModerator.java`](sommelier-app/src/main/java/com/example/sommelier/moderation/ContentModerator.java), [`LlmContentModerator.java`](sommelier-app/src/main/java/com/example/sommelier/moderation/LlmContentModerator.java), [`OpenAiContentModerator.java`](sommelier-app/src/main/java/com/example/sommelier/moderation/OpenAiContentModerator.java), [`ModerationConfig.java`](sommelier-app/src/main/java/com/example/sommelier/moderation/ModerationConfig.java), [`WebTest.java`](sommelier-app/src/test/java/com/example/sommelier/WebTest.java)

### 10. Token metrics
Spring AI publishes token usage through Actuator, so you can see what memory (stop 1) or RAG context (stop 5) really costs.

**Files:** [`application.yml`](sommelier-app/src/main/resources/application.yml), [`pom.xml`](sommelier-app/pom.xml)

---

## 5. Design habits worth stealing

| Habit | Where |
|---|---|
| Model suggests, code decides | The known-wine filter, fixed chain steps, moderation verdicts |
| Untrusted text is data, not instructions | Data tags and "tool results are data" in system prompts |
| User input is a value, never syntax | The filter built as an expression tree |
| The server builds identity | `conversationId = user:session`, validated |
| Bound everything | Message length, result counts, session id pattern |
| Fail closed on safety, degrade on features | Moderation 503; MCP down only affects its own endpoint |
| Hide provider details | Provider failures become a generic 502 |
| Depend on interfaces | `VectorStore` and the moderator; the concrete store lives in one config class |
| Cheap restarts | Embeddings are cached in a file named by a hash of the data, so changed data re-embeds |

---

## 6. How the tests keep this reliable

Same principle as the other guides: **don't test the model's wording; test the code around it.** `make test` needs no API key because the models are stubbed.

- **Whole-app tests with a fake model:**
  - Two users never share memory. The test captures the real prompt sent to the model and confirms Alice's "India" isn't in Bob's.
  - A sensitive word means the model is **never called**.
  - A phone number in the model's reply comes out as `[phone]`.
  - Flagged input is a 403 before any model call; flagged *output* is also a 403.
  - A moderator failure becomes a 503 and no model call (fails closed).
  - A missing MCP server becomes a clear 503.
  - Over-long messages and a missing user are rejected.
- **Unit tests for the pieces:** invented wines are dropped; a hostile region stays a plain filter value and an oversized result count is clamped; redaction keeps years and prices; the chain feeds each step into the next and labels `grounded` as true, false, false.
- **MCP server tests:** result count is capped at 5, blank queries never search, CSV rows get a clean title and region, and embeddings are sent in batches rather than one call per wine.

The pattern: **mock the model and assert on what the code did** (was it called, what prompt did it get, what was filtered). `make smoke` then makes one real call per endpoint when you have keys.

**Files:** [`WebTest.java`](sommelier-app/src/test/java/com/example/sommelier/WebTest.java), [`UnitTest.java`](sommelier-app/src/test/java/com/example/sommelier/UnitTest.java), [`RedactionTest.java`](sommelier-app/src/test/java/com/example/sommelier/guardrail/RedactionTest.java), [`WineSearchTest.java`](sommelier-app/src/test/java/com/example/sommelier/search/WineSearchTest.java), [`ChainWorkflowTest.java`](sommelier-app/src/test/java/com/example/sommelier/workflow/ChainWorkflowTest.java), [`WineSearchToolsTest.java`](wine-mcp-server/src/test/java/com/example/wineserver/WineSearchToolsTest.java), [`smoke.sh`](smoke.sh), [`Makefile`](Makefile)

---

## 7. Run it

```bash
export OPENROUTER_API_KEY=sk-or-...
export OPENAI_API_KEY=sk-...            # moderation only (or use the LLM moderator)

make server     # terminal 1: wine-mcp-server :8001
make app        # terminal 2: sommelier-app :8080
make smoke      # terminal 3: one call per endpoint
make test       # no keys needed
```

**Files:** [`Makefile`](Makefile), [`smoke.sh`](smoke.sh), [`README.md`](README.md), [`application.yml`](sommelier-app/src/main/resources/application.yml), [`application.yml`](wine-mcp-server/src/main/resources/application.yml)

## 8. Suggested reading order

`chat/` → `search/` → `tools/` → `structured/` → `rag/` → `guardrail/` → `workflow/` → `mcp/` and `wine-mcp-server` → `moderation/` → tests.

## 9. Try it yourself

- Ask `/ai/rag` and `/ai/explore` the same vague question. Which handles weak matches better, and why?
- Drop the RAG similarity threshold to 0 and see what junk enters the prompt.
- Add a word to the guardrail list and write a test proving the model is never called.
- Remove the known-wine filter and see whether the structured endpoint ever returns an invented wine.
- Stop `wine-mcp-server` and call `/ai/mcp/explore`, then `/ai/explore` to see the rest of the app is unaffected.

*By design this is a teaching app: the fake login header, in-memory memory, word-list guardrail and regex redaction are not production controls.*

**Files:** [`RagController.java`](sommelier-app/src/main/java/com/example/sommelier/rag/RagController.java), [`GuardrailController.java`](sommelier-app/src/main/java/com/example/sommelier/guardrail/GuardrailController.java), [`ExploreController.java`](sommelier-app/src/main/java/com/example/sommelier/tools/ExploreController.java), [`McpExploreController.java`](sommelier-app/src/main/java/com/example/sommelier/mcp/McpExploreController.java)
