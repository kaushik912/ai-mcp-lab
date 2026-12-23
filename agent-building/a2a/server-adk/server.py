"""Joke and quote agents built with ADK, each exposed over A2A on its own port."""

import asyncio

import uvicorn
from google.adk.a2a.utils.agent_to_a2a import to_a2a
from google.adk.agents.llm_agent import Agent
from google.adk.models.lite_llm import LiteLlm

MODEL = "openrouter/deepseek/deepseek-v4.1-flash"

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


async def main() -> None:
    servers = [
        uvicorn.Server(uvicorn.Config(to_a2a(agent, port=port), port=port))
        for agent, port in ((joke_agent, 8001), (quote_agent, 8002))
    ]
    await asyncio.gather(*(server.serve() for server in servers))


if __name__ == "__main__":
    asyncio.run(main())
