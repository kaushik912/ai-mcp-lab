# A2A server (Google ADK)

The joke and quote agents in Python. `to_a2a()` turns each ADK agent into an
A2A server with its own agent card.

A hand-written Java version of the same demo is in
[server-handwritten](../server-handwritten/README.md). The client is
[client-adk](../client-adk/README.md).

## Run

Both terminals need `OPENROUTER_API_KEY`. Start from the repo root.

```bash
# terminal 1: joke agent on 8001, quote agent on 8002
cd agent-building/a2a/server-adk && uv run python server.py

# terminal 2: client
cd agent-building/a2a/client-adk
A2A_AGENTS=http://localhost:8001,http://localhost:8002 \
  uv run python main.py "give me an inspiring quote"
```
