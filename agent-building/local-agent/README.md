# ADK local sub-agents (Java)

A host agent with two local sub-agents, joke and quote, in one program. ADK
routes by each agent's `description`: no servers, cards or HTTP between agents.
All the code is in `Agents.java`.

The same demo with remote agents over A2A:
[server-handwritten](../a2a/server-handwritten/README.md) and
[server-spring-ai](../a2a/server-spring-ai/README.md).

## Run

```bash
export OPENROUTER_API_KEY=...
cd agent-building/local-agent
./mvnw compile exec:java
```

Open http://localhost:8000 and select `host`. Local development only.

`.mvn/jvm.config` forces IPv4: without it, a Windows browser may not reach the
server running in WSL.

## Stack

Java 17, Google ADK 2.0.1, LangChain4j 1.23.0 (model via OpenRouter), Maven.
