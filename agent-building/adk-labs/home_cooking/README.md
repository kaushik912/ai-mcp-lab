# Home Cooking Agents (ADK multi-agent)

Adapted from [MuscleAI](https://github.com/mattia33011/MuscleAI): same structure (root agent routing to 2 specialists via `sub_agents`), new use case.

```
kitchen_host (root)
├── chef          # recipes, techniques, substitutions, "what can I make with X"
└── meal_planner  # weekly plan, grocery list, meal prep
```

Model: `openrouter/deepseek/deepseek-v4.1-flash` via LiteLLM. Key from `OPENROUTER_API_KEY` env var.

## Run

```bash
cd agent-building/adk-labs/home_cooking
uv venv && uv pip install -r requirements.txt
uv run adk web     # pick "kitchen_host" in the UI
```

## Try

- `I have eggs, spinach, onions and bread. What can I make in 15 minutes?` → chef
- `Plan vegetarian dinners for 2 people this week, max 30 min, with a grocery list` → meal_planner
- `My dal is too salty, how do I fix it?` → chef
