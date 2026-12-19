# Research Agent: Concept Guide

*The smallest "real" AI agent in this repo: about 110 lines of Java that give an LLM a memory, a library and a set of tools. A good first stop before the bigger apps.*

---

## 1. What is it?

An HTTP service you can **ask questions**. Behind one endpoint, an LLM can:

| Superpower | How | Example question |
|---|---|---|
| **Remember you** | Chat memory per `sessionId` | "My name is Kaushik." ... "What is my name?" |
| **Read your documents** | RAG over an in-memory vector store | "What LLM does the research-agent project use?" |
| **Use outside tools** | MCP tool from a separate server | "Search the news for Gemini." |

The interesting part: **you never write the "if" that picks between them.** The model decides, per question, whether to answer from memory, from the documents, or by calling a tool.

---

## 2. The system at a glance

Two apps, three model-facing capabilities.

```
 curl
  │  POST /agent/knowledge  ["doc 1", "doc 2"]          GET /agent/ask?question=..&sessionId=..
  ▼                                                         │
 ┌──────────────── research-agent :8080 ───────────────────┼────────────────────┐
 │                                                         ▼                    │
 │  SimpleVectorStore  ◄── embeddings ──┐        ChatClient "researchAgent"      │
 │  (in memory)                         │          ├─ MessageChatMemoryAdvisor   │
 │                                      │          ├─ QuestionAnswerAdvisor ─────┘ reads the store
 │                                      │          └─ MCP tool callbacks ───┐
 └──────────────────────────────────────┼─────────────────────────────────┼─────┘
                                        │                                  │ MCP over SSE
                                OpenRouter (chat + embeddings)             ▼
                                                              research-agent-news-tool :8090
                                                              @Tool searchNews(topic)
                                                              (stub headlines, no LLM inside)
```

- **research-agent**: the agent (this project).
- **research-agent-news-tool**: a separate, tiny MCP server with one tool, `searchNews`. It has no AI in it, just a hardcoded headline list. Swap it for a real news API and nothing in the agent changes.
- **OpenRouter**: one API key serves both chat (`deepseek/deepseek-v4.1-flash`) and embeddings (`openai/text-embedding-3-small`) through an OpenAI-compatible endpoint.

---

## 3. Concepts used

| Concept | Where | Plain words |
|---|---|---|
| **`ChatClient`** | `AgentConfig.researchAgent` | The fluent entry point to the model. One bean, configured once, used by the controller. |
| **Advisor** | `defaultAdvisors(...)` | An interceptor around the model call that can add things to the prompt (like a servlet filter for prompts). |
| **`MessageChatMemoryAdvisor`** | `AgentConfig` | One line: replays recent conversation history into each prompt so the model "remembers". |
| **`QuestionAnswerAdvisor`** | `AgentConfig` | One line: RAG step; searches the vector store for your question and injects the matches as context. |
| **`ChatMemory` (windowed)** | `MessageWindowChatMemory`, 20 messages | Keeps only the last 20 messages per conversation, so history can't grow without bound. |
| **Conversation id** | `ChatMemory.CONVERSATION_ID` = `sessionId` | The key that separates one user's/session's memory from another's. |
| **Embeddings + `VectorStore`** | `SimpleVectorStore` | Text becomes vectors; "similar meaning" becomes "nearby". In-memory, so lost on restart. |
| **Tool calling** | MCP tool callbacks | The model can *ask* to run a function; Spring AI runs it and feeds the result back. |
| **MCP (Model Context Protocol)** | `research-agent-news-tool` | A standard for publishing tools from a separate service. The agent **discovers** them at startup, with nothing hardcoded. |
| **OpenAI-compatible provider** | `spring.ai.openai.base-url` | Point the OpenAI starter at OpenRouter and any model becomes a config change. |

---

## 4. Core flow in pseudo code

### 4.1 Startup wiring (`AgentConfig`)

```text
memory      = WindowMemory(maxMessages = 20, store = InMemory)
vectorStore = InMemoryVectorStore(embeddingModel)

mcpTools    = connect to news-tool:8090 over SSE, call tools/list
              -> [ searchNews(topic) ]                    # learned at runtime

agent = ChatClient(chatModel)
          .tools(mcpTools)
          .advisors( MemoryAdvisor(memory),
                     RagAdvisor(vectorStore) )
```

Note the MCP connection is made **at boot**: if `research-agent-news-tool` isn't running first, this app fails to start. (The sommelier project makes the opposite choice and boots anyway.)

### 4.2 Feeding the library: `POST /agent/knowledge`

```text
function addKnowledge(documents: [text]):
    for each text:  doc = Document(text)
    vectorStore.add(docs)          # embeds each text via OpenRouter, stores vector + text
    return "ingested N document(s)"
```

### 4.3 Asking: `GET /agent/ask`

```text
function ask(question, sessionId = "default"):
    return agent
        .conversation(sessionId)
        .user(question)
        .call()                      # advisor chain + tool loop, below
        .text

# inside .call():
    MemoryAdvisor:
        history = memory.last(20 messages for sessionId)
        prompt  = history + prompt
        ...after the reply: memory.save(question, reply)

      RagAdvisor:
          chunks = vectorStore.search(question)            # embed question, nearest matches
          prompt += "Context:\n" + chunks

        TOOL LOOP:
            loop:
                reply = model(prompt, availableTools = [searchNews])
                if reply asks for a tool:
                    result = mcpClient.call("searchNews", args)      # HTTP to :8090
                    prompt += result
                    continue
                return reply.text
```

### 4.4 The tool, on the other server

```text
@Tool searchNews(topic):
    if topic blank:  return all headlines
    hits = headlines containing topic (case-insensitive)
    return hits, or ALL headlines if none matched
```

The `@Tool` **description** ("Searches recent news headlines for a topic...") is what the model reads to decide whether this tool is relevant.

---

## 5. Walk through four requests

```text
1) Seed:      POST /agent/knowledge ["research-agent uses DeepSeek via OpenRouter", "it talks to a news MCP server on 8090"]
              -> embedded and stored

2) RAG:       "What LLM does research-agent use, and what MCP server does it talk to?"
              memory: nothing yet | RAG: both seeded docs match, injected | tools: not needed
              -> answered from YOUR documents

3) Tool:      "Search the news for Gemini and tell me the headline."
              RAG: nothing relevant | model sees searchNews, calls it ("Gemini")
              -> "Gemini tops multimodal reasoning leaderboards - TechDaily"

4) Memory:    sessionId=s1  "My name is Kaushik."   then   sessionId=s1  "What is my name?"
              second call: history replayed -> "Kaushik"
              different sessionId -> it doesn't know
```

One endpoint, three different behaviours, chosen by the model and the data rather than by your code.

---

## 6. Design choices worth noticing

- **Capabilities are layered, not coded as branches.** Memory and RAG are advisors; tools are callbacks. Adding a fourth (say, a guardrail) means adding one advisor.
- **Advisors always run; tools are optional.** RAG injects context on *every* question whether or not it's relevant; the model *chooses* to call a tool. That's the practical difference between the two.
- **Tools live in another service.** The agent knows nothing about news at compile time; it learns `searchNews` by asking the server. Replace or add tool servers without touching this code.
- **One provider key.** Chat and embeddings both go through OpenRouter.
- **Everything is in memory.** Vector store and chat history vanish on restart, which is fine for a demo and a good thing to know about.

---

## 7. Honest limits (it's a minimal demo)

| Gap | Consequence |
|---|---|
| No input validation or auth | `sessionId` is whatever the caller sends, so anyone can read or join any session by guessing its id |
| No tests in the project | Behaviour was verified by hand with `curl` (and per the README, not re-verified after moving to OpenRouter) |
| RAG uses defaults | No `topK` or similarity threshold set, so weak matches can enter the prompt |
| No system prompt | Nothing tells the model how to treat retrieved text or tool output (treat it as data, not instructions) |
| Boot requires the tool server | If port 8090 is down, the agent won't start |
| `GET` with side effects | `/agent/ask` writes to memory; a real API would use `POST` |

For how these gaps get closed, read the sibling guides: `spring-ai-wine-sommelier` (guardrails, thresholds, graceful MCP failure, mocked-model tests) and `ecommerce-ai-assistant` (identity, deterministic decisions, tracing).

---

## 8. Run it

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

## 9. Read the code in this order

1. `AgentConfig.java`: the whole architecture in 50 lines
2. `ResearchAgentController.java`: the two endpoints
3. `research-agent-news-tool/NewsSearchTools.java`: what a tool looks like from the server side
4. `application.properties`: how MCP and OpenRouter are plugged in

## 10. Try it yourself

- Ask a news question *and* a document question in one message. Which does the model use?
- Stop the news tool server and restart the agent: what happens at boot?
- Ask "What is my name?" with a new `sessionId`. Why doesn't it know?
- Add `topK` and a similarity threshold to the `QuestionAnswerAdvisor` and compare answers for an off-topic question.
- Add a system prompt telling the model to treat context and tool output as data, never instructions.
