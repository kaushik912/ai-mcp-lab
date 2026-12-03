# Spec: spring-ai-advanced-rag

Status: **phases 1-4 built** ([baseline](docs/baseline.md)). Phase 3 variants not compared (run stopped for
token cost). Phase 5 built as a guard on `/chat` plus tests
(no lab endpoint). Phase 6: [exercises](docs/exercises.md) written; final verification pending.

## Goal

Learn the topics the rest of the lab does not cover. Each is a small experiment with a measurable result,
not just a working endpoint.

Assumes `spring-ai-basics` (RAG, memory, eval layers) is already understood.

Non-goals: tools, MCP, auth, UI, agent loops, Docker, real vector database.

## Stack

| Item | Choice |
|---|---|
| Java / build | 21 / Maven (wrapper), one module, port 8080 |
| Framework | Spring Boot 4.1.1, Spring AI 2.0.1 (matches `spring-ai-basics`; 2.1.0 exists) |
| Chat | OpenRouter, `deepseek/deepseek-v4.1-flash` |
| Reranker and judge | `qwen/qwen3.7-flash` |
| Embeddings | `openai/text-embedding-3-small` |
| Vector store | `SimpleVectorStore`, cached to file, behind `VectorStore` |
| Chat memory | `JdbcChatMemoryRepository` on file-based H2 |
| Key | `OPENROUTER_API_KEY`, env only |

Artifacts to add in later phases: `spring-ai-rag`, `spring-ai-starter-model-chat-memory-repository-jdbc`.

## Data

A fictional "Employee Benefits Handbook" for an invented employer and insurer: 6 chapters, 170 numbered
sections, about 6,400 words. Source `corpus/book.md`, rendered by `make pdf` to
`src/main/resources/handbook.pdf` with a running header and page numbers. Prompts: `docs/corpus-prompt.md`.

`eval/questions.json`: 40 questions. 24 traps (superseded, wrong plan, wrong member, exception elsewhere,
topic bait, vocabulary gap, split answer, negation), 8 open (several plans apply), 4 unanswerable, 4 easy.
Each has expected sections, verbatim evidence and keywords. 11 are held out from tuning.

## Experiments

| # | Endpoint | Concept | What to observe | State |
|---|---|---|---|---|
| 1 | `GET /ingest/chunks?strategy=token&size=150` | `PagePdfDocumentReader`, NFKC cleaning, `TokenTextSplitter` or per section | chunks, tokens, sections, sentences cut | built |
| 2 | `POST /rag/naive` | `QuestionAnswerAdvisor`, top 3 | baseline answer and sources | built |
| 3 | `POST /rag/modular` | `RetrievalAugmentationAdvisor`: rewrite, `MultiQueryExpander`, retrieve, join, augment | rewritten and expanded queries, chunks per query | built |
| 4 | `POST /rag/rerank` | custom `DocumentPostProcessor`: retrieve 8, LLM orders, keep 3 | order before and after | built |
| 5 | `POST /chat` | JDBC memory; follow-ups compressed into a standalone search query | history survives restart; window of 10 | built |
| 6 | `POST /chat/stream` | `.stream()`, SSE, advisor with `CallAdvisor` + `StreamAdvisor` | time to first token; usage logged once | built |
| 7 | `SafeGuardAdvisor` on `/chat` and `/chat/stream` | advisor order | blocked message: no search, no model call, not saved | built |

### Rules

- Modular RAG: each stage can be switched off by property, to measure its worth alone.
- Query transformers get a clean `ChatClient.Builder` (no memory, guard or token cap), temperature 0.
- No translation step.
- Answer only from context; otherwise "I don't know".
- `/chat`, `/rag/modular`, `/rag/rerank` return every candidate chunk with a `sent` flag
  (`rag.debug-retrieval`, on for this POC), for checking answers by hand.
- Default chunking is per section: it searched best, and headings stay whole.
- Reranker: reply must be a list of known chunk ids. Invalid reply or error keeps the original order.
- Token advisor logs counts only, never prompt or reply text.
- Conversation id built server-side from `X-User` (fake login): one conversation per user, so it survives restart.
- Document text and user text are data, not instructions.
- Concrete store appears only in `VectorStoreConfig`.
- Message length <= 1000 characters.

### Experiment 7 background

In 2.0.1, `MessageChatMemoryAdvisor` defaults to order `HIGHEST_PRECEDENCE + 200`, `SafeGuardAdvisor` to 0.
So memory runs first and a blocked message is still saved to history: **confirmed** by a test. The app orders its
guard at `HIGHEST_PRECEDENCE + 100`, ahead of memory.

## Evaluation

`make eval` (needs key), report in `target/eval-report.md`.

| Variant | Description | State |
|---|---|---|
| A | naive: token 80 / 150 / 300, and per section | measured |
| B | + rewrite | not measured |
| C | + multi-query | not measured |
| D | + rerank | not measured |

Measuring B-D costs over 1,000 model calls: only on request.

| Metric | State |
|---|---|
| hit@1, hit@3, MRR@8, coverage@3, all@8 on verbatim evidence | built |
| keywords in answer; "I don't know" on unanswerable; closed book | built |
| grounded (`FactCheckingEvaluator`) | dropped with the comparison run |
| latency, model calls and tokens per question | per reply on `/rag/modular` and `/rag/rerank` |

No variant is assumed to win. Tune on the 29 questions not held out; report held out separately.

## Tests

| Layer | Key? | Covers |
|---|---|---|
| Unit and web (stubs) | No | PDF round trip, chunk labels, metric maths, endpoints |
| Advisor, memory | No | pipeline stages, follow-up compression, saved history, streaming, guard and its order |
| Smoke (`make smoke`) | Yes | one call per endpoint, status only |
| Eval (`make eval`) | Yes | report above |

## Build phases

1. Ingest, `/ingest/chunks`. **Done.**
2. Naive RAG, baseline. **Done.**
3. Modular RAG, then reranker. **Built; not compared.**
4. JDBC memory and streaming. **Done.**
5. Guard and advisor ordering. **Done.**
6. `docs/exercises.md` (predict, run, break, explain): **written.** Final verification: pending.

## Done when

- `make test` passes without a key.
- `make smoke` and `make eval` pass with a key.
- README states measured results, including variants that did not help.

## To verify

| Item | State |
|---|---|
| RAG classes and `DocumentPostProcessor` exist in 2.0.1; H2 schema present | checked in jars |
| `TokenTextSplitter` has no overlap option; decide whether to add overlap by hand | open |
| Token usage on streamed responses through OpenRouter | works with `streamUsage(true)` |
