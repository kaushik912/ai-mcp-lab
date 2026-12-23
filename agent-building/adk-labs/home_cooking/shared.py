import os

from google.adk.models.lite_llm import LiteLlm

MODEL = "openrouter/deepseek/deepseek-v4.1-flash"


def createLLM():
    # LiteLLM reads OPENROUTER_API_KEY from the environment for "openrouter/*" models.
    if not os.getenv("OPENROUTER_API_KEY"):
        raise EnvironmentError("OPENROUTER_API_KEY not set")
    return LiteLlm(model=MODEL)
