# Incident Triage Agent: Concept Guide

*An AI agent with no framework: about 165 lines of Python. Read this to understand what an "agent" really is, before any library hides it from you.*

---

## 1. What does it do?

You describe an outage in one sentence, such as *"checkout-service is returning 500s since 14:00"*. The agent investigates the way a junior on-call engineer would and reports a likely root cause and fix.

In the sample data, it looks at the service logs, sees the database connection pool is exhausted, checks recent deployments, notices a release that shrank the pool from 20 to 5, and concludes: **roll back or restore the pool size.**

The interesting part is what you *don't* write. There is no code saying "first read logs, then check deployments". The model decides what evidence it needs and when it has enough.

**Files:** [`README.md`](README.md), [`agent.py`](agent.py)

---

## 2. The big idea: an agent is just a loop

Think of a detective and an assistant.

- The **LLM is the detective.** It's smart, but it sits in a locked room. It can't open a log file or call an API.
- **Your code is the assistant.** It can fetch things, but it doesn't know what to look for.
- They talk through notes passed under the door: the detective writes "please get me the logs for checkout-service", the assistant fetches them and slips the result back, and this repeats until the detective says "I've got it, here's the answer."

```
  you ──► LLM ──► "I need the logs"  ──► your code runs the tool ──► result back to LLM ──┐
           ▲                                                                              │
           └──────────────────────────────────────────────────────────────────────────────┘
           (repeat until the LLM replies with plain text instead of a request: that's the answer)
```

That's the whole agent. Every framework (Spring AI, LangChain, ADK) wraps this same loop.

**Files:** [`agent.py`](agent.py) (`run_agent`)

---

## 3. Concepts, in plain words

**Tool calling.** The model can't run code. Instead you give it a *menu* of functions, each described by name, purpose and parameters. When it wants one, it replies with a structured request ("call `get_service_logs` with service=checkout-service, minutes=30") instead of normal text. Your program does the actual work. Remember this: the model only ever *asks*.

**Files:** [`agent.py`](agent.py) (`TOOL_SPECS`)

**The model has no memory.** Each call starts from a blank slate. To make it feel like a conversation, your code keeps a running list of everything said so far (the instructions, the incident, the model's requests, the tool results) and sends the whole list every time. That list *is* the agent's memory.

**Files:** [`agent.py`](agent.py) (`run_agent`)

**Roles in that list.** Messages are labelled by who said them: the *system* sets the persona and rules, the *user* describes the incident, the *assistant* is the model (including its tool requests), and *tool* carries results back. Each tool result is stamped with the id of the request it answers, so the model can match answers to questions.

**Files:** [`agent.py`](agent.py) (`run_agent`)

**Tool inputs are untrusted.** The model writes the arguments, and models make mistakes: wrong types, out-of-range values, made-up fields. So each tool declares its inputs as a typed schema with limits (for example, look-back minutes must be 1–120), and unknown fields are rejected. That one definition does two jobs: it's what the model reads to know how to call the tool, and it's what your code enforces.

**Files:** [`agent.py`](agent.py) (`GetServiceLogsInput`)

**Errors are just more information.** If the model asks for a tool that doesn't exist, or passes bad arguments, the program doesn't crash. It sends the error back as text ("minutes: must be at most 120"), and the model usually fixes its next request. Short, specific messages work best because they're cheap and actionable.

**Files:** [`agent.py`](agent.py) (`execute_tool`)

**Know who is at fault.** Bad arguments from the model are reported as "your input was invalid". A crash inside the tool itself is a different problem and is reported differently. Mixing them up would send the model chasing a mistake it didn't make.

**Files:** [`agent.py`](agent.py) (`execute_tool`)

**A hard stop.** The loop is capped at 6 rounds. Without a cap, a confused model could keep calling tools forever, burning time and money.

**Files:** [`agent.py`](agent.py) (`MAX_ITERATIONS`)

**A backup model.** Through OpenRouter, a list of models can be given: if the first is down or rate-limited, the next one answers. Your code doesn't have to handle that.

**Files:** [`agent.py`](agent.py) (`FALLBACK_MODEL`)

**Swappable providers.** OpenRouter speaks the same protocol as OpenAI, so the standard OpenAI library works by changing only the URL and key.

**Files:** [`agent.py`](agent.py) (`client`)

**Fake tools on purpose.** The log and deployment tools return fixed data. That keeps the demo repeatable and free of real infrastructure, and it shows that the agent logic doesn't care whether a tool is real. Replace the stub with a real log search and the loop stays identical.

**Files:** [`agent.py`](agent.py) (`get_service_logs`)

---

## 4. Why this small design is worth studying

- **It shows where the intelligence is.** Choosing which tool to use and when to stop is the model's job. Validating, executing and limiting are yours.
- **It makes frameworks less magical.** When Spring AI runs a `@Tool` method, or an agent library "plans", this loop is what's happening underneath.
- **Safety lives in ordinary code.** Input limits, the iteration cap and error handling are plain, testable logic and don't depend on the model behaving.
- **Everything is visible.** The program prints each round (which tool was requested, what came back), so you can watch the reasoning unfold.

---

## 5. Python ↔ Java map

| Python here | Java / Spring equivalent |
|---|---|
| Pydantic model | record + Bean Validation |
| Field limits (`ge`, `le`) | `@Min` / `@Max` |
| Reject unknown fields | strict JSON deserialisation |
| Tool dictionary (name → schema, function) | tool registry / bean lookup by name |
| Schema generated from the model class | springdoc generating a schema from a DTO |
| The loop | Spring AI's tool-calling loop around `@Tool` methods |
| Iteration cap | a cap on total tool calls |

The Java projects in this repo do the same thing with the framework doing the looping for you.

**Files:** [`agent.py`](agent.py), [`pyproject.toml`](pyproject.toml)

---

## 6. Run it

```bash
cd python/py-incident-triage-agent
cp .env.example .env              # add your OPENROUTER_API_KEY
uv sync
uv run agent.py "checkout-service is returning 500s since 14:00"
```

Needs Python 3.12+. The output prints each round, then the final root cause.

**Files:** [`README.md`](README.md), [`pyproject.toml`](pyproject.toml), [`agent.py`](agent.py)

## 7. Where to look in the code

Start with `run_agent` (the loop), then `execute_tool` (validate, run, report errors), then the two tool input models and mock tools, and finally the tool registry that turns functions into the menu the model sees.

## 8. Try it yourself

- Ask about a service other than `checkout-service`. The tools find nothing: how does the answer change?
- Add a third tool, such as metrics, and see whether the model uses it without being told to.
- Lower the iteration cap to 1 and read the "gave up" result.
- Tighten a tool's limit and watch how the model reacts to the error message.
- Print the full message list at the end: that's everything the agent "knows".

**Files:** [`agent.py`](agent.py) (`MAX_ITERATIONS`), [`agent.py`](agent.py) (`TOOLS`)
