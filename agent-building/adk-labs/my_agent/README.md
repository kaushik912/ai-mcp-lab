# my_agent

An algebra tutor defined in YAML (`root_agent.yaml`), no Python code. Needs
`OPENROUTER_API_KEY`.

## Build

```bash
cd agent-building/adk-labs/my_agent
uv venv && uv pip install google-adk litellm
```

## Run

```bash
.venv/bin/adk run .
```
