"""
Week 1: Incident Triage Agent — raw tool-calling loop, no frameworks.

Flow (think of it as a hand-rolled DispatcherServlet):
  1. Send conversation + tool schemas to the LLM.
  2. If the LLM replies with tool_calls -> run the matching Python function,
     append the result as a "tool" message, loop again.
  3. If the LLM replies with plain text -> that's the final root-cause answer.

Run:  uv run agent.py "checkout-service is throwing 500s since 14:00"
"""

import json
import os
import sys
from typing import Callable

from dotenv import load_dotenv
from openai import OpenAI, pydantic_function_tool
from pydantic import BaseModel, ConfigDict, Field, ValidationError

load_dotenv()  # reads .env into os.environ (like Spring loading application.properties)

# ---------------------------------------------------------------------------
# Config — OpenRouter only. The OpenAI SDK speaks the same wire protocol,
# so we just swap base_url + key (like pointing a RestTemplate at a new host).
# ---------------------------------------------------------------------------
PRIMARY_MODEL = "deepseek/deepseek-v4.1-flash"
FALLBACK_MODEL = "qwen/qwen3.7-flash"
MAX_ITERATIONS = 6  # circuit breaker: never loop forever on a confused model

client = OpenAI(
    base_url="https://openrouter.ai/api/v1",
    api_key=os.environ["OPENROUTER_API_KEY"],  # KeyError = fail fast, like a missing @Value
)


# ---------------------------------------------------------------------------
# Tool input schemas. A Pydantic BaseModel ≈ a Java record + Bean Validation.
# extra="forbid" rejects unknown fields (like @JsonIgnoreProperties(ignoreUnknown=false)).
# ---------------------------------------------------------------------------
class GetServiceLogsInput(BaseModel):
    """Fetch recent error logs for a service."""

    model_config = ConfigDict(extra="forbid")
    service_name: str = Field(description="Service name, e.g. 'checkout-service'")
    minutes: int = Field(ge=1, le=120, description="Look-back window in minutes")


class GetRecentDeploymentsInput(BaseModel):
    """List deployments for a service in the last N hours."""

    model_config = ConfigDict(extra="forbid")
    service_name: str = Field(description="Service name, e.g. 'checkout-service'")
    hours: int = Field(ge=1, le=48, description="Look-back window in hours")


# ---------------------------------------------------------------------------
# Mock tools. Plain functions taking the validated model — no DI container needed.
# ---------------------------------------------------------------------------
def get_service_logs(args: GetServiceLogsInput) -> str:
    if args.service_name != "checkout-service":
        return f"No errors found for {args.service_name} in last {args.minutes}m."
    return "\n".join(
        [
            "14:02:11 ERROR HikariPool-1 - Connection is not available, request timed out after 30000ms",
            "14:02:12 ERROR PaymentController - 500 Internal Server Error: ERR_DB_POOL_EXHAUSTED",
            "14:03:40 WARN  HikariPool-1 - maximumPoolSize=5 (was 20)",
        ]
    )


def get_recent_deployments(args: GetRecentDeploymentsInput) -> str:
    return json.dumps(
        [
            {
                "service": args.service_name,
                "version": "v2.14.0",
                "deployed_at": "13:58",
                "change": "Refactor DB config; spring.datasource.hikari.maximum-pool-size 20 -> 5",
            }
        ]
    )


# Tool registry: name -> (input schema, function). A dict here plays the role of
# Spring's ApplicationContext bean lookup by name.
TOOLS: dict[str, tuple[type[BaseModel], Callable]] = {
    "get_service_logs": (GetServiceLogsInput, get_service_logs),
    "get_recent_deployments": (GetRecentDeploymentsInput, get_recent_deployments),
}

# JSON-schema tool definitions sent to the LLM, generated from the Pydantic models
# (like springdoc generating OpenAPI from your DTOs).
TOOL_SPECS = [pydantic_function_tool(schema, name=name) for name, (schema, _) in TOOLS.items()]


def execute_tool(name: str, raw_args: str) -> str:
    """Run one tool call. Always returns a string — errors are fed back to the LLM
    as text so it can self-correct, instead of crashing the loop."""
    entry = TOOLS.get(name)
    if entry is None:
        return f"Error: unknown tool '{name}'"
    schema, func = entry

    # Step 1: validate args. Separate try so a ValidationError raised *inside* the
    # tool isn't mistaken for bad LLM arguments.
    try:
        args = schema.model_validate_json(raw_args)
    except ValidationError as e:
        # Compact "field: message" lines — no pydantic doc URLs, fewer tokens.
        details = "; ".join(f"{'.'.join(map(str, err['loc'])) or 'args'}: {err['msg']}" for err in e.errors())
        return f"Error: invalid arguments for tool '{name}': {details}"

    # Step 2: run the tool.
    try:
        return func(args)
    except Exception as e:
        return f"Error: exception while executing tool '{name}': {e}"


def run_agent(incident: str) -> str:
    # The conversation is just a list of dicts — the LLM is stateless, we resend it all each turn.
    messages: list[dict] = [
        {
            "role": "system",
            "content": "You are an SRE incident triage agent. Use the tools to gather evidence, "
            "then reply with a concise root cause and a recommended fix.",
        },
        {"role": "user", "content": incident},
    ]

    for iteration in range(1, MAX_ITERATIONS + 1):
        response = client.chat.completions.create(
            model=PRIMARY_MODEL,
            messages=messages,
            tools=TOOL_SPECS,
            # OpenRouter-specific: if the primary model is down/rate-limited, try the next one.
            extra_body={"models": [PRIMARY_MODEL, FALLBACK_MODEL]},
        )
        msg = response.choices[0].message
        print(f"\n--- iteration {iteration} (model: {response.model}) ---")

        # No tool calls => the LLM is done; its text is the final answer.
        if not msg.tool_calls:
            return msg.content or "(empty answer)"

        # Echo the assistant's tool-call request back into history (the API requires it
        # so each tool result can reference its tool_call_id).
        messages.append(msg.model_dump(exclude_none=True))

        for call in msg.tool_calls:
            print(f"LLM -> {call.function.name}({call.function.arguments})")
            result = execute_tool(call.function.name, call.function.arguments)
            print(f"tool -> {result[:200]}")
            messages.append({"role": "tool", "tool_call_id": call.id, "content": result})

    return f"Gave up after {MAX_ITERATIONS} iterations without a final answer."


# Python's equivalent of `public static void main` — only runs when executed directly,
# not when imported (e.g. by Week 2's FastAPI app).
if __name__ == "__main__":
    incident = " ".join(sys.argv[1:]) or "checkout-service is returning HTTP 500s since 14:00. Find the root cause."
    print("\n=== ROOT CAUSE ===\n" + run_agent(incident))
