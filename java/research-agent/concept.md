# Research Agent: Concept Guide

*The smallest "real" AI agent in this repo: about 110 lines of Java that give an LLM a memory, a library and a set of tools. A good first stop before the bigger apps.*

---

## 1. What is it?

An HTTP service you can ask questions. Behind one endpoint, an LLM can:

| Superpower | How | Example |
|---|---|---|
| **Remember you** | Chat memory per `sessionId` | "My name is Kaushik." then "What is my name?" |
| **Read your documents** | RAG over an in-memory vector store | "What LLM does the research-agent project use?" |
| **Use outside tools** | A tool from a separate MCP server | "Search the news for Gemini." |

The interesting part: **you never write the "if" that chooses between them.** For each question the model works out whether to answer from memory, from the documents, or by calling a tool.

**Files:** [`README.md`](README.md), [`ResearchAgentController.java`](src/main/java/com/example/researchagent/ResearchAgentController.java)

---

## 2. The system at a glance

```
 curl
  │  POST /agent/knowledge  [docs]          GET /agent/ask?question=..&sessionId=..
  ▼                                                │
 ┌────────────── research-agent :8080 ─────────────┼──────────────────┐
 │  vector store (in memory) ◄─ embeddings         ▼                  │
 │                                       ChatClient                   │
 │                                         ├─ memory advisor          │
 │                                         ├─ RAG advisor ──► reads store
 │                                         └─ MCP tools ──┐           │
 └────────────────────────────────────────────────────────┼──────────┘
        chat + embeddings via OpenRouter                  ▼
                                          research-agent-news-tool :8090
                                          searchNews (stub headlines)
```

- **research-agent** is the agent itself (this project).
- **research-agent-news-tool** is a tiny separate MCP server with a single tool, `searchNews`. It has no AI inside, just a hardcoded headline list. Swap it for a real news API and the agent doesn't change.
- **OpenRouter** serves both chat (`deepseek/deepseek-v4.1-flash`) and embeddings (`openai/text-embedding-3-small`) through one key and an OpenAI-compatible endpoint.

**Files:** [`AgentConfig.java`](src/main/java/com/example/researchagent/AgentConfig.java), [`ResearchAgentController.java`](src/main/java/com/example/researchagent/ResearchAgentController.java), [`application.properties`](src/main/resources/application.properties), [`NewsSearchTools.java`](../research-agent-news-tool/src/main/java/com/example/newssearchtool/NewsSearchTools.java)

---

## 3. Concepts, in plain words

**`ChatClient`.** The model's front door. It's configured once, with its advisors and tools, then used for every question.

**Files:** [`AgentConfig.java`](src/main/java/com/example/researchagent/AgentConfig.java)

**Advisors.** Interceptors that add things to the prompt before it reaches the model, like filters for a web request. This app has two:
- **Memory advisor:** replays recent conversation history so the model "remembers".
- **RAG advisor:** searches your documents for the question and adds the best matches to the prompt.

**Files:** [`AgentConfig.java`](src/main/java/com/example/researchagent/AgentConfig.java)

**Chat memory.** Models are stateless, so memory is simulated by resending history. It's windowed to the last 20 messages so it can't grow forever, and keyed by `sessionId`, so one session's history stays separate from another's.

**Files:** [`AgentConfig.java`](src/main/java/com/example/researchagent/AgentConfig.java)

**RAG (retrieval-augmented generation).** You post documents to the app. Each is turned into an embedding and stored. When a question arrives, it's embedded too, the closest documents are found and shown to the model so it answers from *your* facts. The store is in memory, so it's lost on restart.

**Files:** [`AgentConfig.java`](src/main/java/com/example/researchagent/AgentConfig.java), [`ResearchAgentController.java`](src/main/java/com/example/researchagent/ResearchAgentController.java)

**Tool calling.** The model can ask for a function to be run and then use the result. It only ever *asks*; Spring AI runs the function.

**Files:** [`AgentConfig.java`](src/main/java/com/example/researchagent/AgentConfig.java)

**MCP (Model Context Protocol).** A standard way for a separate service to publish tools. The agent doesn't hardcode `searchNews`: at startup it asks the news server what it offers and learns the tool and its description. The description is what the model reads to decide when the tool is relevant.

**Files:** [`application.properties`](src/main/resources/application.properties), [`AgentConfig.java`](src/main/java/com/example/researchagent/AgentConfig.java), [`NewsSearchTools.java`](../research-agent-news-tool/src/main/java/com/example/newssearchtool/NewsSearchTools.java)

**Advisors versus tools.** This is the most useful distinction in the project:
- Advisors run **every time**: memory and RAG are applied to every question whether or not they help.
- Tools are **optional**: the model chooses whether to call one.

**Files:** [`AgentConfig.java`](src/main/java/com/example/researchagent/AgentConfig.java)

**An OpenAI-compatible provider.** Pointing the OpenAI starter at OpenRouter's URL means switching models is a config change.

**Files:** [`application.properties`](src/main/resources/application.properties)

---

## 4. Four requests, four behaviours

1. **Seed:** post two documents about the project. They're embedded and stored.
2. **RAG question:** *"What LLM does research-agent use, and what MCP server does it talk to?"* Both documents match and are injected, and the answer comes from your own text.
3. **Tool question:** *"Search the news for Gemini."* Nothing in the documents matches, so the model sees the `searchNews` tool, calls it, and reports the headline.
4. **Memory:** with `sessionId=s1`, say "My name is Kaushik", then ask "What is my name?" It answers correctly, but a different session id doesn't know.

One endpoint, three behaviours, chosen by the model and the data rather than by your code.

**Files:** [`ResearchAgentController.java`](src/main/java/com/example/researchagent/ResearchAgentController.java), [`README.md`](README.md)

---

## 5. Design choices worth noticing

- **Capabilities are layered, not branched.** Memory and RAG are advisors and tools are callbacks. Adding a fourth capability, such as a guardrail, means adding one more advisor.
- **Tools live elsewhere.** The agent knows nothing about news at compile time. You can replace or add tool servers without touching this code.
- **One key for everything.** Chat and embeddings both go through OpenRouter.
- **Everything is in memory,** which keeps the demo simple.
- **The agent needs its tool server at startup.** Start `research-agent-news-tool` first, because the agent connects to it during boot.

**Files:** [`AgentConfig.java`](src/main/java/com/example/researchagent/AgentConfig.java), [`application.properties`](src/main/resources/application.properties)

---

## 6. Read it next to the other projects

This project is deliberately minimal. The sibling guides show what gets added as an agent matures: `spring-ai-wine-sommelier` (guardrails, similarity thresholds, graceful MCP failure, mocked-model tests) and `ecommerce-ai-assistant` (server-side identity, deterministic decisions, tracing).

**Files:** [`spring-ai-wine-sommelier/concept.md`](../spring-ai-wine-sommelier/concept.md), [`ecommerce-ai-assistant/concept.md`](../ecommerce-ai-assistant/concept.md)

---

## 7. Run it

```bash
# terminal 1: the MCP tool server, port 8090 (start FIRST)
cd java/research-agent-news-tool && ./mvnw spring-boot:run

# terminal 2: the agent, port 8080
cd java/research-agent
export OPENROUTER_API_KEY=sk-or-...
./mvnw spring-boot:run
```

```bash
curl -s -X POST localhost:8080/agent/knowledge -H 'Content-Type: application/json' \
  -d '["research-agent uses DeepSeek via OpenRouter."]'
curl -s -G localhost:8080/agent/ask --data-urlencode "question=What LLM does research-agent use?"
curl -s -G localhost:8080/agent/ask --data-urlencode "question=Search the news for Gemini"
```

Stack: Java 17, Spring Boot 4.1, Spring AI 2.0 (MCP client over WebFlux/SSE, OpenAI starter, vector store), Maven.

**Files:** [`README.md`](README.md), [`pom.xml`](pom.xml), [`application.properties`](src/main/resources/application.properties)

## 8. Read the code in this order

1. `AgentConfig`: the whole architecture in about 50 lines
2. `ResearchAgentController`: the two endpoints
3. `research-agent-news-tool/NewsSearchTools`: what a tool looks like from the server side
4. `application.properties`: how MCP and OpenRouter are plugged in

## 9. Try it yourself

- Ask a news question and a document question in one message. Which does the model use?
- Stop the news tool server and restart the agent: what happens at boot?
- Ask "What is my name?" with a new `sessionId`. Why doesn't it know?
- Add a result count and similarity threshold to the RAG advisor and compare answers to an off-topic question.
- Add a system prompt telling the model to treat context and tool output as data, never instructions.

**Files:** [`AgentConfig.java`](src/main/java/com/example/researchagent/AgentConfig.java), [`ResearchAgentController.java`](src/main/java/com/example/researchagent/ResearchAgentController.java), [`application.properties`](src/main/resources/application.properties)
