# currency-converter

An ADK agent that converts money between currencies with live reference rates
from [Frankfurter](https://api.frankfurter.dev). The model runs on OpenRouter
through LiteLLM, so set `OPENROUTER_API_KEY`.

## Build

```bash
cd agent-building/adk-labs/currency-converter
uv sync
```

## Run

```bash
agents-cli run "What is 250 USD in INR?"   # one question
agents-cli playground                      # chat UI in the browser
```

## Test and evaluate

```bash
uv run pytest tests                        # calls the model
agents-cli eval generate                   # run the eval cases
uv run python tests/eval/grade_local.py    # grade them
```

`agents-cli eval run` is not used here: its grading step needs Google Cloud
credentials.

## Code

| File | What it holds |
|---|---|
| `app/agent.py` | model, instruction, agent |
| `app/tools.py` | `convert_currency` |
| `app/fast_api_app.py` | server; set `OTEL_TO_CLOUD=true` to send traces to Google Cloud |
| `tests/eval/datasets/basic-dataset.json` | eval cases |
