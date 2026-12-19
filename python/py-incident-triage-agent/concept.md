# Incident Triage Agent: Concept Guide

*An AI agent with no framework. About 165 lines of Python that show what every agent library does underneath: a `while` loop, a list of messages and a few functions.*

---

## 1. What does it do?

You describe an outage in one sentence. The agent investigates like a junior SRE and reports a root cause.

```text
$ uv run agent.py "checkout-service is returning 500s since 14:00"

--- iteration 1 ---
LLM -> get_service_logs({"service_name":"checkout-service","minutes":30})
tool -> ERROR HikariPool-1 - Connection is not available ... WARN maximumPoolSize=5 (was 20)
--- iteration 2 ---
LLM -> get_recent_deployments({"service_name":"checkout-service","hours":6})
tool -> v2.14.0 deployed 13:58: DB pool size 20 -> 5
--- iteration 3 ---
=== ROOT CAUSE ===
Deploy v2.14.0 cut the DB connection pool from 20 to 5; the pool is exhausted. Roll back or restore 20.
```

The model **chooses which evidence to gather**, reads it, and decides when it knows enough. The code never says "first fetch logs, then deployments".

---

## 2. The one idea: an agent is a loop

```
        ┌───────────────────────────────────────────────┐
        ▼                                               │
  send messages + tool menu ──► LLM ──► wants a tool? ──yes──► run it, append result
                                          │
                                          no
                                          ▼
                                   final answer (done)
```

Everything else is detail. Compare to a web request: the LLM is like a client that keeps asking for data until it's satisfied, and your code is the server that answers each request.

---

## 3. Concepts used

| Concept | Where | Plain words |
|---|---|---|
| **Tool calling (function calling)** | `TOOL_SPECS`, `msg.tool_calls` | You describe functions as JSON schemas. The model replies "please call X with these arguments" instead of text. **The model never runs code; your program does.** |
| **Stateless LLM** | `messages` list | The model remembers nothing. You resend the whole conversation each turn. |
| **Message roles** | `system`, `user`, `assistant`, `tool` | `system` sets behaviour, `user` is the incident, `assistant` is the model's reply (including tool requests), `tool` carries a result back. |
| **`tool_call_id`** | `messages.append({... "tool_call_id": call.id})` | Pairs each result with the request that asked for it. The API requires this. |
| **Schema from a model class** | `pydantic_function_tool(...)` | A Pydantic class is turned into the JSON schema the LLM reads, so the schema and the validation never drift apart. |
| **Argument validation** | `model_validate_json`, `ge/le`, `extra="forbid"` | The model's arguments are untrusted input: ranges are enforced (`minutes` 1–120) and unknown fields are rejected. |
| **Errors as text** | `execute_tool` returns `"Error: ..."` | A bad call doesn't crash the loop. The error goes back to the model, which usually corrects itself and retries. |
| **Iteration cap** | `MAX_ITERATIONS = 6` | A circuit breaker so a confused model can't loop (and bill) forever. |
| **Model fallback** | `extra_body={"models": [primary, fallback]}` | An OpenRouter feature: if the first model is down or rate-limited, it tries the next one. |
| **OpenAI-compatible endpoint** | `base_url="https://openrouter.ai/api/v1"` | The OpenAI SDK speaks a common protocol, so switching providers is a URL and key change. |
| **Mock tools** | `get_service_logs`, `get_recent_deployments` | Deterministic fake data, so the demo is repeatable and needs no real infrastructure. |

---

## 4. The code in pseudo code

### 4.1 Setup

```text
client = OpenAI(baseUrl = OpenRouter, apiKey = env.OPENROUTER_API_KEY)    # missing key = fail at startup

tools = {
   "get_service_logs":       (GetServiceLogsInput,        function),
   "get_recent_deployments": (GetRecentDeploymentsInput,  function),
}
toolSpecs = [ jsonSchemaFrom(model) for each tool ]      # what the LLM is shown as its "menu"
```

### 4.2 The loop (`run_agent`)

```text
function runAgent(incident):
    messages = [ system("You are an SRE triage agent. Use tools to gather evidence, then give root cause + fix"),
                 user(incident) ]

    for i in 1..MAX_ITERATIONS:
        reply = llm(model = primary (fallback = secondary), messages, tools = toolSpecs)

        if reply has no tool_calls:
            return reply.text                         # the answer

        messages.add(reply)                           # must echo the assistant's request into history
        for each call in reply.tool_calls:
            result = executeTool(call.name, call.arguments)
            messages.add( toolMessage(call.id, result) )

    return "Gave up after N iterations"
```

### 4.3 Running one tool safely (`execute_tool`)

```text
function executeTool(name, rawJsonArgs):
    entry = tools[name]
    if not found:  return "Error: unknown tool"            # model hallucinated a tool name

    try   args = validate(rawJsonArgs, entry.schema)       # step 1: is the MODEL's input valid?
    catch ValidationError e:
          return "Error: invalid arguments: field: message; ..."     # short, token-cheap, fixable

    try   return entry.function(args)                      # step 2: run the real function
    catch Exception e:
          return "Error: exception while executing tool: " + e
```

Two separate `try` blocks on purpose. A validation failure *inside* a tool is a bug in the tool, not a mistake by the model, and shouldn't be reported as "your arguments were bad".

---

## 5. Why the design choices matter

- **Everything returns a string.** Tool results, errors and "unknown tool" are all just text for the model to read. One uniform path keeps the loop trivial.
- **Self-correction through error messages.** Telling the model *what* was wrong ("minutes: must be ≤ 120") lets it fix the call next iteration. Compact `field: message` lines save tokens.
- **Validate at the boundary.** The tool functions receive a typed, range-checked object, so they stay simple and trustworthy.
- **Hard limits.** The iteration cap bounds cost and latency; `ge/le` bounds each tool's workload.
- **The loop is the product.** Frameworks such as Spring AI's `ChatClient`, LangChain or ADK hide this exact loop. Knowing it makes their behaviour (and bugs) understandable.

---

## 6. Java ↔ Python map

| Python here | Java / Spring equivalent |
|---|---|
| `pydantic.BaseModel` | record + Bean Validation |
| `Field(ge=1, le=120)` | `@Min` / `@Max` |
| `extra="forbid"` | reject unknown JSON properties |
| `TOOLS` dict (name → schema, function) | bean lookup by name / tool registry |
| `pydantic_function_tool` | springdoc generating a schema from a DTO |
| `load_dotenv()` | Spring reading `application.properties` |
| the `while` loop | what Spring AI's tool-calling loop does for `@Tool` methods |
| `if __name__ == "__main__":` | `public static void main` |
| `MAX_ITERATIONS` | Spring AI `maxTotalToolCalls`-style caps |

This is the same concept as the `@Tool` + `ChatClient` projects in the Java folder, with the framework removed.

---

## 7. Run it

```bash
cd python/py-incident-triage-agent
cp .env.example .env              # put your OPENROUTER_API_KEY in it
uv sync
uv run agent.py "checkout-service is returning 500s since 14:00"
```

Requires Python 3.12+, with `openai`, `pydantic` and `python-dotenv`. The printed trace shows each iteration, the tool the model asked for, and what the tool returned, so the loop is visible as it runs.

## 8. Read the code in this order

1. `run_agent`: the loop (about 25 lines)
2. `execute_tool`: validate, then run, errors as text
3. The two input models and mock tools
4. `TOOLS` / `TOOL_SPECS`: how a function becomes something the model can request

## 9. Try it yourself

- Run it with a different service name (`payments-service`) and watch the tools return "No errors found". How does the final answer change?
- Add a third tool, for example `get_service_metrics(service_name, metric)`, with its own input model and a mock result. Does the model use it unprompted?
- Lower `MAX_ITERATIONS` to 1 and read the "Gave up" message.
- Make a tool's range stricter (`le=10`) and see how the model reacts to the validation error text.
- Print `messages` at the end: it's the entire "memory" of the agent.
