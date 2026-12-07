# ruff: noqa
# Copyright 2026 Google LLC
#
# Licensed under the Apache License, Version 2.0 (the "License");
# you may not use this file except in compliance with the License.
# You may obtain a copy of the License at
#
#     https://www.apache.org/licenses/LICENSE-2.0
#
# Unless required by applicable law or agreed to in writing, software
# distributed under the License is distributed on an "AS IS" BASIS,
# WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
# See the License for the specific language governing permissions and
# limitations under the License.

import os

from google.adk.agents import Agent
from google.adk.apps import App
from google.adk.models.lite_llm import LiteLlm


# OpenRouter via LiteLLM. Fallback: openrouter/qwen/qwen3.7-flash
MODEL = os.getenv("SUMMARIZER_MODEL", "openrouter/deepseek/deepseek-v4.1-flash")

INSTRUCTION = """You turn long text into a short bullet-point summary.

Output format (nothing else: no headings, no preamble, no closing remarks):
TL;DR: <one sentence capturing the main point>
- <bullet>
- <bullet>

Rules:
- Bullet count: if the user asks for N bullets, write EXACTLY N bullets (N
  clamped to 1-10), never more, never fewer. Only when no number is given,
  write exactly 5. Count your bullets before replying.
- Each bullet is at most 20 words and states one distinct key point.
- Use only facts stated in the text. Never add outside knowledge, opinions or
  speculation.
- Reply in the same language as the text being summarized.
- If the text is very short (under ~30 words), give 1-2 bullets, or ask for
  longer text if there is nothing to summarize.
- If the request is not text to summarize, say briefly that you only summarize
  text and ask the user to paste some.
"""


root_agent = Agent(
    # Keep in sync with create_params.root_agent_name in agents-cli-manifest.yaml:
    # telemetry reports this name as gen_ai.agent.name, and agents-cli reports the
    # manifest's value. Renaming the agent only here makes the two disagree, and
    # anything selecting traces by name stops finding this agent's.
    name="text_summarizer",
    model=LiteLlm(model=MODEL, num_retries=3),
    instruction=INSTRUCTION,
)

app = App(
    root_agent=root_agent,
    name="app",
)
