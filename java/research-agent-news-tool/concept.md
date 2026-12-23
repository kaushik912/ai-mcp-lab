# research-agent-news-tool: Concept Guide

*The "server side" of MCP in its smallest form: one tool, no AI inside, about 50 lines of Java.*

---

## 1. What is it?

A tiny Spring Boot service that **publishes one tool, `searchNews`**, so that an AI agent can use it. Give it a topic and it returns matching news headlines.

It contains **no LLM, no API key and no database.** Its headlines are a hardcoded list. That's deliberate: this project exists to show what an MCP *server* looks like, and nothing else gets in the way.

Its companion is [`research-agent`](../research-agent/), the MCP *client* that discovers this tool and lets a model decide when to call it.

**Files:** [`README.md`](README.md), [`NewsSearchTools.java`](src/main/java/com/example/newssearchtool/NewsSearchTools.java), [`NewsSearchService.java`](src/main/java/com/example/newssearchtool/NewsSearchService.java)

---

## 2. The big idea: a tool is a menu item, MCP is the menu format

Think of a restaurant.

- The **agent's model is the customer.** It's clever but can't cook.
- This **service is the kitchen**, and `searchNews` is one dish on offer.
- **MCP (Model Context Protocol) is the menu format.** Any customer that reads that format can discover what the kitchen serves and order from it, with no custom wiring between the two.

```
 research-agent (MCP client)                    research-agent-news-tool (MCP server)
   "what tools do you have?"  ─────────────►   "searchNews: Searches recent news headlines..."
   model decides: "I need news on Gemini"
   "run searchNews(topic='Gemini')"  ───────►  filters the headline list
                                    ◄───────   ["Gemini tops multimodal reasoning leaderboards - TechDaily"]
```

Because the menu is a standard, the agent never has to know this service exists at compile time. It asks at startup and learns the tool name, its purpose and its parameters.

**Files:** [`NewsSearchTools.java`](src/main/java/com/example/newssearchtool/NewsSearchTools.java), [`AgentConfig.java`](../research-agent/src/main/java/com/example/researchagent/AgentConfig.java)

---

## 3. Concepts, in plain words

**MCP server.** A service that advertises tools (and can run them) in a standard way. Here Spring AI's MCP server starter does the protocol work: it answers "what tools do you have?" and "please run this one" over HTTP, so the project contains no protocol code.

**Files:** [`pom.xml`](pom.xml), [`application.properties`](src/main/resources/application.properties)

**A tool is just a method.** `searchNews` is an ordinary Java method annotated `@Tool`. Spring AI reads its signature and annotations to produce the description the model sees.

**Files:** [`NewsSearchTools.java`](src/main/java/com/example/newssearchtool/NewsSearchTools.java)

**The description is the interface.** The model never sees the code. It sees only the tool's name, a one-sentence description ("Searches recent news headlines for a topic and returns matching headlines") and each parameter's description ("topic or keyword to search news for"). That wording is how the model decides *whether* and *how* to call the tool, so writing good descriptions is the real craft of tool design.

**Files:** [`NewsSearchTools.java`](src/main/java/com/example/newssearchtool/NewsSearchTools.java)

**Registration.** One small bean tells Spring AI which objects contain tools. Anything annotated `@Tool` on those objects is published. Adding a second tool means adding another annotated method.

**Files:** [`NewsSearchToolApplication.java`](src/main/java/com/example/newssearchtool/NewsSearchToolApplication.java)

**Thin tool, swappable service.** The tool class only forwards to `NewsSearchService`, which holds the data. The code comment says it plainly: replace the stub with a real news API and the tool's contract, and therefore the agent, doesn't change. The interface stays still while the implementation changes underneath.

**Files:** [`NewsSearchTools.java`](src/main/java/com/example/newssearchtool/NewsSearchTools.java), [`NewsSearchService.java`](src/main/java/com/example/newssearchtool/NewsSearchService.java)

**Friendly fallback behaviour.** A blank topic returns every headline. A topic with no match also returns every headline, so the model always gets something to work with instead of an empty result.

**Files:** [`NewsSearchService.java`](src/main/java/com/example/newssearchtool/NewsSearchService.java)

**No identity, no secrets.** The server knows nothing about the user or the model. It receives a topic and returns text, which makes it safe and simple to run and reason about.

**Files:** [`NewsSearchTools.java`](src/main/java/com/example/newssearchtool/NewsSearchTools.java)

**Separate process, separate port.** It runs on `8090`, apart from the agent on `8080`. Tools can be owned, deployed and scaled independently of the agents that use them, which is the main practical benefit of MCP.

**Files:** [`application.properties`](src/main/resources/application.properties)

---

## 4. Why a project this small is useful

- **It isolates the server half of MCP.** Most tutorials show the client; here you see exactly what a provider has to write: one class with one annotated method.
- **It shows how little a tool needs.** No framework ceremony beyond the starter and one registration bean.
- **It demonstrates the separation of roles.** The model reasons, the agent orchestrates, and the tool server does one dull, reliable thing.
- **It's a template.** Copy it, rename the method and swap the data source, and you have a tool server for logs, tickets, inventory or anything else.

**Files:** [`NewsSearchTools.java`](src/main/java/com/example/newssearchtool/NewsSearchTools.java)

---

## 5. How it fits with the agent

| Part | Responsibility |
|---|---|
| Model | Reads the tool's description and decides to ask for it |
| `research-agent` (MCP client) | Connects at startup, lists tools, forwards the model's request, returns the result |
| **This project (MCP server)** | Advertises `searchNews` and executes it |
| `NewsSearchService` | Holds the headlines (stub data) |

The agent must be started *after* this server, because it connects to it during boot.

**Files:** [`AgentConfig.java`](../research-agent/src/main/java/com/example/researchagent/AgentConfig.java), [`application.properties`](../research-agent/src/main/resources/application.properties), [`NewsSearchService.java`](src/main/java/com/example/newssearchtool/NewsSearchService.java)

---

## 6. Run it

```bash
cd java/research-agent-news-tool
./mvnw spring-boot:run          # port 8090, no API key needed
```

Check it's up by asking it for its tools:

```bash
curl -s -X POST http://localhost:8090/mcp \
  -H "Content-Type: application/json" \
  -H "Accept: application/json, text/event-stream" \
  -d '{"jsonrpc":"2.0","id":1,"method":"tools/list"}'
```

The response lists `searchNews`. In practice you don't call it by hand; `research-agent` discovers and uses it for you.

Stack: Java 17, Spring Boot 4.1, Spring AI MCP server starter (WebMVC), Maven.

**Files:** [`README.md`](README.md), [`pom.xml`](pom.xml), [`application.properties`](src/main/resources/application.properties)

## 7. Read the code in this order

1. `NewsSearchTools`: the whole idea in one annotated method
2. `NewsSearchService`: the stub data and the matching rule
3. `NewsSearchToolApplication`: the single registration bean

## 8. Try it yourself

- Rewrite the tool description to something vague and see whether the agent still chooses it.
- Add a second `@Tool` method (for example, `latestHeadline`) and check it appears in the tools list.
- Replace `NewsSearchService` with a call to a real news API without touching `NewsSearchTools`.
- Ask the agent a question that needs no news, and watch it skip the tool.

**Files:** [`NewsSearchTools.java`](src/main/java/com/example/newssearchtool/NewsSearchTools.java), [`NewsSearchService.java`](src/main/java/com/example/newssearchtool/NewsSearchService.java)
