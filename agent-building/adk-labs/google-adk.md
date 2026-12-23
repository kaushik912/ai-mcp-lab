# Google ADK (Agent Development Kit)

## Agent: the four core parameters

| Parameter | Role |
|---|---|
| `model` | The reasoning engine (LLM) that powers the agent |
| `name` | Unique identifier for the agent |
| `description` | What the agent does; other agents read it to decide routing and delegation |
| `instruction` | The system prompt: persona, boundaries, and how to carry out the task |

```python
from google.adk.agents import Agent

root_agent = Agent(
    model="gemini-3.8-flash",
    name="text_summarizer",
    description="Turns long text into short bullet-point summaries.",
    instruction="Summarize the user's text as a TL;DR line plus 5 bullets...",
)
```

## `description` vs `instruction`

| | `description` | `instruction` |
|---|---|---|
| Read by | Peer agents (external) | The agent itself (internal) |
| Purpose | Decide task routing and delegation | Guide its tone, rules, and actions |

## Name the main agent `root_agent`

Always assign the main agent to a variable named `root_agent`, so ADK tools (`adk web`, `adk run`, `adk api_server`) and cloud deployment runtimes can find it.

```text
my_agent/
├── __init__.py   # from . import agent
└── agent.py      # root_agent = Agent(...)
```

## Config-based agent (YAML, no Python)

```bash
adk create --type=config my_config_agent
```

Creates `my_config_agent/` with `root_agent.yaml` + `.env`, instead of `agent.py`. The agent's model, name, description and instruction live in the YAML. `--type` defaults to `code`; the CLI docs mark `config` as not fully ready yet.

## Local sub-agent vs remote agent

- **Local sub-agent:** lives inside your own program (coworker at the next desk).
- **Remote agent:** separate program, reached over the network via A2A (phoning another company).

| | Local sub-agent | Remote agent |
|---|---|---|
| Runs in | your program | its own program |
| You need | its code | its address (agent card) |
| Talk via | direct, in memory | messages over HTTP (A2A) |
| Can fail because | code or model fails | also network, server off, wrong address |
| Who controls it | you | whoever runs it |

"Remote" means **separate program**, not distance: an agent on the same laptop can still be remote. It can be written in another language.

`RemoteA2aAgent` wraps a remote agent so it goes into `sub_agents=[...]` like a local one:

```python
from google.adk.agents.remote_a2a_agent import RemoteA2aAgent

joke = RemoteA2aAgent(
    name="joke_agent",
    description="Tells jokes",  # host LLM routes on this
    agent_card="http://localhost:8080/joke/.well-known/agent-card.json",
)
```

## Run agents

```bash
adk web                    # Web UI (from agent dir, or parent dir to list all agents)
adk web my_agent           # Web UI (from parent dir)
adk run my_agent           # Terminal chat; AGENT path is required
adk run my_agent "2x=8?"   # One-shot query, then exit
adk api_server             # REST API server (same dir rules as adk web)
```

`adk web` / `adk api_server` take an optional `AGENTS_DIR` (default: current dir): either a folder of agents or a single agent folder. Both are unauthenticated, local dev only.
