"""One remote A2A agent with two local sub-agents behind it."""

import uvicorn
from google.adk.a2a.utils.agent_to_a2a import to_a2a
from google.adk.agents.llm_agent import Agent
from google.adk.models.lite_llm import LiteLlm

MODEL = "openrouter/deepseek/deepseek-v4.1-flash"
PORT = 8003

joke_agent = Agent(
    name="joke_agent",
    model=LiteLlm(model=MODEL),
    description="Tells jokes.",
    instruction="Reply with exactly one short, original joke about what the user asks for.",
)

quote_agent = Agent(
    name="quote_agent",
    model=LiteLlm(model=MODEL),
    description="Gives inspirational quotes.",
    instruction='Reply with exactly one short inspirational quote and its author: "quote" - Author.',
)

# Callers only see this agent; its description is what they choose it by.
entertainment_agent = Agent(
    name="entertainment_agent",
    model=LiteLlm(model=MODEL),
    description="Tells jokes and gives inspirational quotes.",
    instruction="Transfer to the sub-agent that fits the request.",
    sub_agents=[joke_agent, quote_agent],
)

if __name__ == "__main__":
    uvicorn.run(to_a2a(entertainment_agent, port=PORT), port=PORT)
