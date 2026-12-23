"""Chat with the math tutor agent in the terminal.

Run from my_first_agent/:  .venv/bin/python chat.py
Type 'quit' (or Ctrl+D) to exit.
"""

import asyncio

from dotenv import load_dotenv
from google.adk.agents import Agent
from google.adk.models.lite_llm import LiteLlm
from google.adk.runners import Runner
from google.adk.sessions import InMemorySessionService
from google.genai.types import Content, Part

load_dotenv(".env")

APP_NAME = "math_tutor_app"
USER_ID = "student_1"
SESSION_ID = "session_001"

agent = Agent(
    model=LiteLlm(model="openrouter/deepseek/deepseek-v4.1-flash"),
    name="math_tutor",
    instruction="""You are a patient math tutor.
    Guide students through problems step-by-step.
    Don't just give answers - help them discover solutions.""",
)


async def main():
    session_service = InMemorySessionService()
    runner = Runner(agent=agent, app_name=APP_NAME, session_service=session_service)
    await session_service.create_session(
        app_name=APP_NAME, user_id=USER_ID, session_id=SESSION_ID
    )

    while True:
        try:
            text = input("\nYou: ").strip()
        except EOFError:
            break
        if text.lower() == "quit":
            break
        if not text:
            continue

        message = Content(role="user", parts=[Part(text=text)])
        async for event in runner.run_async(
            user_id=USER_ID, session_id=SESSION_ID, new_message=message
        ):
            if event.is_final_response() and event.content and event.content.parts:
                print(f"\nTutor: {event.content.parts[0].text}")


if __name__ == "__main__":
    asyncio.run(main())
