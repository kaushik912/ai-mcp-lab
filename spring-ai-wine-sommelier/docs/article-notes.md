# Article notes: Agentic AI through Spring AI

Source: Amrit Shankar Dutta, "Agentic AI through Spring AI: Basic Examples", Medium, 17 Jun 2025.
https://medium.com/@amrit08ju/agentic-ai-through-spring-ai-basic-examples-c2b70bd89347

Summary in own words. Snippets shortened.

## Article stack

Java 21, Spring Boot 3.4.6, Spring AI 1.1.0-SNAPSHOT (MCP part: 1.1.0), Gradle, OpenAI `gpt-4o-mini` + `text-embedding-3-small`, ChromaDB 1.0.0 in Docker. Data: wine reviews from [weaviate-tutorials/DEMO-text-search-wines](https://github.com/weaviate-tutorials/DEMO-text-search-wines).

## The ideas

### 1. Hello LLM + memory (`/ai/chat`)
LLM is stateless; a memory advisor resends the last N messages per conversation id.

```java
var memory = MessageWindowChatMemory.builder().maxMessages(5).build();
builder.defaultAdvisors(MessageChatMemoryAdvisor.builder(memory).build()).build();
// per call
.advisors(a -> a.param(ChatMemory.CONVERSATION_ID, conversationId))
```

### 2. Vector search (`/ai/chroma`, `/ai/chroma/meta`)
Text is searched by meaning. Results carry score and metadata; metadata filter narrows them.

```java
vectorStore.similaritySearch(SearchRequest.builder().query(q).topK(3).build());
```

### 3. Tool calling (`/ai/wine_explore`)
Vector search wrapped as a `@Tool`; the model decides when to call it.

### 4. Structured output
`.entity(WineDetails.class)` maps the reply to a record.

### 5. RAG (`/ai/rag`)
`QuestionAnswerAdvisor` retrieves and injects context automatically.

| | Tool calling (3) | RAG advisor (5) |
|---|---|---|
| Who decides to search | Model | Always runs |
| Model calls | 2+ | 1 |
| Seen in article | Answer had real wine titles | Answer had generic names |

Generic names: likely because only document text reaches the prompt, not the `title` metadata (my reading, to be confirmed in the rebuild).

### 6. Guardrail (`/ai/guardrail`)
`SafeGuardAdvisor` with a sensitive word list returns a canned refusal.

### 7. Chain workflow (`/ai/chain`)
Three fixed prompts; each step's output feeds the next: extract -> add origin -> summarise (<= 250 words).

### 8. MCP (`/ai/mcp/wine_explore`)
Vector search moved behind an MCP server (Streamable HTTP, port 8001, tool `WineSearch`). Client gets tools via `ToolCallbackProvider`. Tested first with MCP Inspector. Client has a 30s timeout.

### 9. Moderation (`/ai/moderation`)
Moderation model (`omni-moderation-latest`) checks input and output; flagged -> 403. Check failure counts as flagged (fail closed).

### 10. Observability
`/actuator/metrics/gen_ai.client.token.usage`; Langfuse suggested for traces, cost, evals.

### 11. Provider tip
Ollama Cloud and Sarvam work through the OpenAI starter by changing base URL. Author used `PromptChatMemoryAdvisor` where message memory was incompatible.

## What we change in the rebuild

| Article | Problem | Rebuild |
|---|---|---|
| `"title == '" + input + "'"` filter | Filter injection | `FilterExpressionBuilder` |
| `conversationId` from request, default `001` | Anyone reads anyone's history | Derived server-side from user |
| "Guardrail scans output" | `SafeGuardAdvisor` (2.0.1) matches on the **request** | Show that; add own output guard |
| Chain ignores `conversationId` | Chain calls share the default memory conversation | Chain client has no memory |
| Chain step 2 "origin details" | Model's own knowledge, can be invented | Label as ungrounded |
| WebFlux for MCP | Author couldn't get WebMVC working | WebMVC + `STREAMABLE` (supported per current docs) |
| OpenAI moderation model | We chat via OpenRouter; its `/moderations` probe returned 404 | OpenAI moderation with a separate key; LLM classifier as alternative |
| Snapshot versions, Gradle | Stale, differs from lab | Spring AI 2.0.1, Boot 4.1.1, Maven |
| `PromptChatMemoryAdvisor` | Not found in 2.0.1 client-chat jar | Dropped |
| `TRACE` logging | Logs prompts and user data | `INFO` default |
