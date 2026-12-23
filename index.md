# AI Engineering Portfolio (Java)

Spring Boot 4 · Spring AI 2 · MCP · A2A · RAG

Each project isolates **one idea** in a small, readable codebase. Learn a concept in a few minutes, then see how the pieces fit together in the capstone. Four projects also include a friendly `concept.md` walkthrough with pseudo code.

> **Guiding principle:** the LLM talks, Java decides. Models handle language; plain, testable code handles rules, identity and safety.

---

## Find a concept fast

| If you want to see... | Go to |
|---|---|
| A first `ChatClient` call, memory, structured output, RAG, tools, workflows | [spring-ai-basics](java/spring-ai-basics/) |
| One Spring AI concept per endpoint on a single dataset (memory, vector search, tools, RAG, guardrails, moderation, MCP) | [spring-ai-wine-sommelier](java/spring-ai-wine-sommelier/) ([concept.md](java/spring-ai-wine-sommelier/concept.md)) |
| Making LLM output reliable: strict validation plus retry with feedback | [quiz-generator](java/quiz-generator/) ([concept.md](java/quiz-generator/concept.md)) |
| Chunking, modular RAG, query rewriting, reranking, chat memory, streaming | [spring-ai-advanced-rag](java/spring-ai-advanced-rag/) |
| The smallest complete agent: memory, RAG and an MCP tool in about 110 lines | [research-agent](java/research-agent/) ([concept.md](java/research-agent/concept.md)) |
| Building and consuming MCP servers | [mcp-quote-server](java/mcp-quote-server/), [mcp-quote-client](java/mcp-quote-client/), [research-agent-news-tool](java/research-agent-news-tool/), [spring-ai-mcp-demo](java/spring-ai-mcp-demo/) |
| Agent-to-agent delegation over A2A, and local sub-agents | [agent-building](agent-building/) |
| Provider failover with a circuit breaker | [resilience-llm-failover](java/resilience-llm-failover/) |
| Everything together in a realistic, secure assistant | [ecommerce-ai-assistant](java/ecommerce-ai-assistant/) ([concept.md](java/ecommerce-ai-assistant/concept.md)) |

---

## Suggested learning path

```
1. spring-ai-basics            one concept per package: chat, memory, structured output, RAG, tools, workflow
2. spring-ai-wine-sommelier    the same ideas on one dataset, plus guardrails, moderation and MCP
3. quiz-generator              structured output you can trust: plan, validate, retry with feedback
4. research-agent              memory + RAG + MCP tool wired into a single agent
5. spring-ai-advanced-rag      measuring and improving retrieval
6. ecommerce-ai-assistant      the capstone: tools, RAG, MCP, identity and tracing together
```

---

## The projects

### spring-ai-basics: one idea, one endpoint
Each package demonstrates a single Spring AI concept with one curl command: basic chat, memory as an advisor, structured output with a validation advisor and bounded retry, RAG with tenant filtering and an "I don't know" path that skips the LLM, `@Tool` calling with identity via `ToolContext`, and fixed-step workflows.
**Highlights:** layered evals (retrieval checks, golden set, **LLM-as-judge** with a separate judge model and a test that the judge catches hallucinations).

### spring-ai-wine-sommelier: ten concepts, one domain
Memory, vector search, tool calling, structured output, RAG advisor, guardrail advisors, chain workflow, MCP, moderation and token metrics, all on wine reviews (7,470 real reviews, or a bundled sample).
**Highlights:** compare tool calling with the RAG advisor side by side; a custom output-redaction advisor; moderation that fails closed; filters built as values so user input is never parsed as syntax; the whole app tested offline with a mocked model.

### quiz-generator: reliable structured output
Topic and difficulty in, 10 validated multiple-choice questions out.
**Highlights:** bring-your-own-key design (the key is never stored or logged); server-side planning for variety; strict validation whose error messages are fed back to the model; options shuffled server-side; a small interface around the model call so the retry loop is unit-tested without a network.

### spring-ai-advanced-rag: retrieval you can measure
Ingest and chunking, naive RAG, modular RAG (query rewriting and multi-query expansion), LLM reranking, chat memory, streaming, and a chat guard, on a benefits-handbook corpus.
**Highlights:** a recorded baseline with retrieval metrics (hit@k), so each technique is judged by numbers.

### research-agent (+ research-agent-news-tool): the smallest real agent
About 110 lines wire a `ChatClient` with a memory advisor, a RAG advisor and tools discovered at runtime from a separate MCP server.
**Highlights:** the model decides whether to answer from memory, documents or a tool; swapping the news source requires no change to the agent.

### MCP trio: mcp-quote-server, mcp-quote-client, spring-ai-mcp-demo
A minimal MCP server and an LLM-driven client ("MCP is USB for tools": the model chooses tools from their descriptions), plus a multi-service system with person and account services and a client.

### agent-building: agents that delegate
Joke and quote agents served three ways over A2A (protocol written by hand, Spring AI, Google ADK), a Python ADK client that discovers them through their cards, and the same demo with local Java ADK sub-agents.

### resilience-llm-failover: staying up
Chat routed to Gemini by default, with automatic failover to OpenRouter through a Resilience4j circuit breaker.

### ecommerce-ai-assistant (ShopSphere): the capstone
A storefront concierge that handles returns, exchange vouchers, order tracking and product search.
- **Spring AI:** `ChatClient`, advisors (trace, memory, RAG), `@Tool`, `ToolContext`, MCP client
- **Deterministic decisions:** return eligibility is a pure Java function over real delivery dates; the model explains, it cannot override
- **Security by design:** no user id in any tool schema, identity injected from the security context, owner-scoped queries, external carrier never sees the customer
- **Reliable writes:** idempotent returns and vouchers under row locks
- **Observability:** an "Agent X-Ray" drawer shows RAG chunks, local and remote tool calls and the injected user for every reply
- **Tests that fit AI:** policy tables, tool and guardrail tests with many phrasings giving one verdict, a schema test that fails if a tool exposes a user id, and live scenarios asserting on the trace and database rather than on wording

---

## Concepts at a glance

| Concept | Where to see it |
|---|---|
| Advisors (memory, RAG, guardrails, tracing) | wine-sommelier, ecommerce, research-agent |
| Tool calling and `ToolContext` | spring-ai-basics, ecommerce |
| MCP server and client | mcp-quote-*, news-tool, wine-sommelier, ecommerce |
| RAG and retrieval evals | spring-ai-basics, spring-ai-advanced-rag, ecommerce |
| Query rewriting, multi-query, reranking | spring-ai-advanced-rag |
| Structured output with validation and retry | quiz-generator, spring-ai-basics |
| Guardrails and moderation | wine-sommelier |
| LLM-as-judge | spring-ai-basics |
| Server-side identity and owner-scoped data | ecommerce |
| Idempotent writes | ecommerce |
| A2A | agent-building |
| Circuit breaker and failover | resilience-llm-failover |

---

## Testing philosophy

- **Test the system around the model.** Assert on what the code did (tool calls, database rows, prompts sent), not on the model's wording.
- **Layered evals:** deterministic unit tests first, then retrieval checks, then a judge-based pass rate.
- **Offline by default:** mocked models keep most suites fast and key-free; live model tests run when an API key is present.

## Stack

Java 17/21 · Spring Boot 4.1 · Spring AI 2.0 · OpenRouter (chat and embeddings) · MCP (Streamable HTTP and SSE) · A2A · Resilience4j · Maven
