# py-incident-triage-agent

Incident Triage Agent in Python, built up week by week (see `python-weekly.md`).
**Week 1:** raw tool-calling `while` loop, no frameworks. All LLM calls go via OpenRouter.

## Run

```bash
cp .env.example .env          # add your OPENROUTER_API_KEY
uv sync
uv run agent.py "checkout-service is returning 500s since 14:00"
```

## Files

| File | Purpose |
|------|---------|
| `agent.py` | Tool schemas (Pydantic), mock tools, agent loop |
| `pyproject.toml` / `uv.lock` | Deps (≈ `pom.xml` + resolved versions) |
| `.env.example` | Env template |

## Java ↔ Python cheat sheet

| Python | Java/Spring |
|--------|-------------|
| `uv add pkg` | add `<dependency>` to `pom.xml` |
| `pydantic.BaseModel` | record + Bean Validation |
| `dict[str, tuple[...]]` registry | bean lookup by name |
| `if __name__ == "__main__":` | `public static void main` |
| `pydantic_function_tool(Model)` | springdoc generating schema from DTO |
