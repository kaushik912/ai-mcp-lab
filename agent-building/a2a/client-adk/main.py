"""Ask a question; an ADK host routes it to an agent discovered from its A2A card."""

import asyncio
import os
import sys

import httpx
from a2a.types import AgentCard
from google.adk.agents.llm_agent import Agent
from google.adk.agents.remote_a2a_agent import RemoteA2aAgent
from google.adk.models.lite_llm import LiteLlm
from google.adk.runners import InMemoryRunner

MODEL = "openrouter/deepseek/deepseek-v4.1-flash"
AGENT_URLS = os.getenv(
    "A2A_AGENTS", "http://localhost:8080/joke,http://localhost:8080/quote"
).split(",")


def discover(url: str) -> RemoteA2aAgent:
    """Fetch one agent card and wrap it as an ADK sub-agent."""
    response = httpx.get(f"{url}/.well-known/agent-card.json", timeout=10)
    response.raise_for_status()
    card = AgentCard.model_validate(response.json())
    skills = "; ".join(skill.description for skill in card.skills)
    return RemoteA2aAgent(
        name=card.name.lower().replace(" ", "_"),
        description=f"{card.description} Skills: {skills}",
        agent_card=card,
    )


async def main(question: str) -> None:
    host = Agent(
        name="host",
        model=LiteLlm(model=MODEL),
        instruction="Transfer to the sub-agent that fits the request. "
        "If none fits, say you cannot help with it.",
        sub_agents=[discover(url) for url in AGENT_URLS],
    )
    await InMemoryRunner(agent=host).run_debug(question)


if __name__ == "__main__":
    asyncio.run(main(" ".join(sys.argv[1:]) or "tell me a joke about robots"))
