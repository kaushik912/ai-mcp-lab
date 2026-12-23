# A2A with Spring AI

For the hand-written version that shows the protocol on the wire, see
[server-handwritten](../server-handwritten/README.md).

Joke and quote agents served over A2A with the
[Spring AI A2A](https://github.com/spring-ai-community/spring-ai-a2a) starter.
The starter provides the agent card and the JSON-RPC endpoint.

One project, one agent per running app, chosen by Spring profile:

| Profile | Port | Agent |
|---|---|---|
| `joke` (default) | 8001 | Joke Agent |
| `quote` | 8002 | Quote Agent |

Routing is done by the client:
[client-adk](../client-adk/README.md) (Python, Google ADK).

## Run

All terminals need `OPENROUTER_API_KEY`. Start from the repo root.

```bash
# terminal 1
cd agent-building/a2a/server-spring-ai && ./mvnw spring-boot:run -Dspring-boot.run.profiles=joke

# terminal 2
cd agent-building/a2a/server-spring-ai && ./mvnw spring-boot:run -Dspring-boot.run.profiles=quote

# terminal 3
cd agent-building/a2a/client-adk
A2A_AGENTS=http://localhost:8001,http://localhost:8002 \
  uv run python main.py "give me an inspiring quote"
```

## Files

- `AgentConfig.java`: the `AgentCard` and `AgentExecutor` beans
- `application.properties`: model settings and each profile's name, port and instruction

Authorization is turned off (`a2a.authorization.required=false`): local use only.

## Stack

Java 17, Spring Boot 4.1.1, Spring AI 2.0.1, Spring AI A2A 0.4.0
(A2A Java SDK 1.4.0, serves protocol 1.0 and 0.3), Maven.
