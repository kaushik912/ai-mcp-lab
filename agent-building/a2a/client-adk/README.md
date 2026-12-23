# A2A client (Google ADK)

A Python host that discovers agents through their A2A agent cards, picks one
for your question and calls it with `message/send`.

It works with all three servers:

| Server | Agent URLs |
|---|---|
| [server-handwritten](../server-handwritten/README.md) (Java) | default, port 8080 |
| [server-spring-ai](../server-spring-ai/README.md) (Java) | ports 8001 and 8002 |
| [server-adk](../server-adk/README.md) (Python) | ports 8001 and 8002 |

## Build

```bash
cd agent-building/a2a/client-adk && uv sync
```

## Run

Both terminals need `OPENROUTER_API_KEY`. Start from the repo root.

```bash
# terminal 1: server
cd agent-building/a2a/server-handwritten && ./mvnw spring-boot:run

# terminal 2: client
cd agent-building/a2a/client-adk
uv run python main.py "give me an inspiring quote"
```

For the other two servers, set the agent base URLs:

```bash
export A2A_AGENTS=http://localhost:8001,http://localhost:8002
```

`a2a-sdk` is pinned to 0.3 to match the message format of the hand-written
server.
