# Scaffolding manual

How to generate this project by hand and get to a first working reply. Written
for `agents-cli` 1.17.0.

## 1. Prerequisites

- [uv](https://docs.astral.sh/uv/getting-started/installation/)
- `OPENROUTER_API_KEY` exported in your shell (for example in `~/.bashrc`)
- `agents-cli` and its coding-agent skills:

```bash
uvx google-agents-cli setup
```

## 2. Generate the project

```bash
cd agent-building/adk-labs
agents-cli scaffold create currency-converter \
  --agent adk_python --prototype --agent-guidance-filename CLAUDE.md -y -s
cd currency-converter
```

| Flag | Effect |
|---|---|
| `--prototype` | no CI/CD, Terraform or deployment files |
| `-y` | no prompts |
| `-s` | skips the Google Cloud and Gemini checks |

## 3. Switch from Gemini to OpenRouter

The template uses Gemini. Add LiteLLM:

```bash
uv add litellm
```

In `app/agent.py`, replace the `Gemini(...)` model:

```python
from google.adk.models.lite_llm import LiteLlm

root_agent = Agent(
    name="currency_converter",
    model=LiteLlm(model="openrouter/deepseek/deepseek-v4.1-flash", num_retries=3),
    instruction="...",
    tools=[convert_currency],
)
```

In `.env` and `.env.example`, delete the `GOOGLE_*` lines.

## 4. Turn off cloud tracing

In `app/fast_api_app.py`, replace `otel_to_cloud = True` with:

```python
otel_to_cloud = os.getenv("OTEL_TO_CLOUD", "false").lower() == "true"
```

## 5. Add your tool and try it

Replace the sample `get_weather` and `get_current_time` tools with your own
(here in `app/tools.py`), then:

```bash
agents-cli run "What is 250 USD in INR?"
agents-cli playground     # chat UI in the browser
```

## 6. Test and evaluate

- Delete `tests/unit/test_dummy.py` and write tests for your tools.
- Replace the sample cases in `tests/eval/datasets/basic-dataset.json`.
- Change the judge in `tests/eval/response_quality.py` to call LiteLLM.
- Add `tests/eval/grade_local.py` (copy it from this project).

```bash
uv run pytest tests
agents-cli eval generate
uv run python tests/eval/grade_local.py
```

## Gotchas

| You see | Cause and fix |
|---|---|
| `Local server did not start within 30s`, and `DefaultCredentialsError` in `.google-agents-cli/run_server.log` | cloud tracing is on: do step 4 |
| `No module named 'litellm'` from `agents-cli eval run` | grading runs in the CLI's own environment, not the project's |
| `eval run` still asks for default credentials | its grading needs Google Cloud even with a local judge: use `eval generate` and `grade_local.py` |
| A correct reply is graded as "leaking reasoning" | the trace's `responses` includes the model's hidden thinking; `grade_local.py` removes it |
| Agent name mismatch in traces | keep `name=` in `agent.py` the same as `root_agent_name` in `agents-cli-manifest.yaml` |
| Editor says `google.adk` cannot be resolved | select this project's `.venv` as the interpreter |

The scaffold's closing message asks for `GOOGLE_CLOUD_PROJECT` or
`GEMINI_API_KEY`. Ignore it when using OpenRouter.
