import os

from google.adk.agents import Agent
from google.adk.apps import App
from google.adk.models.lite_llm import LiteLlm

from .tools import convert_currency

# OpenRouter via LiteLLM; needs OPENROUTER_API_KEY.
MODEL = os.getenv("CONVERTER_MODEL", "openrouter/deepseek/deepseek-v4.1-flash")

INSTRUCTION = """You convert amounts between currencies.

- Always use convert_currency. Never state a rate or amount it did not return.
- Turn currency names into ISO 4217 codes (dollars -> USD, rupees -> INR).
  A plain "dollars" means USD.
- Call the tool once for each conversion requested.
- Reply in one or two sentences per conversion: the converted amount, the rate
  and the rate's date.
- If the tool returns an error, explain it plainly.
- If the amount or a currency is missing, ask for it.
- Decline anything that is not currency conversion with exactly one sentence
  and nothing after it.
"""


root_agent = Agent(
    # Keep in sync with create_params.root_agent_name in agents-cli-manifest.yaml:
    # telemetry reports this name as gen_ai.agent.name, and agents-cli reports the
    # manifest's value. Renaming the agent only here makes the two disagree, and
    # anything selecting traces by name stops finding this agent's.
    name="currency_converter",
    model=LiteLlm(model=MODEL, num_retries=3),
    instruction=INSTRUCTION,
    tools=[convert_currency],
)

app = App(
    root_agent=root_agent,
    name="app",
)
