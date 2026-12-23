# my_first_agent

A math tutor agent. Needs `OPENROUTER_API_KEY`.

## Build

```bash
cd agent-building/adk-labs/my_first_agent
uv venv && uv pip install google-adk litellm python-dotenv
```

## Run

```bash
.venv/bin/python chat.py     # terminal chat
.venv/bin/adk run .          # or through the ADK CLI
```
