"""Local LLM-as-judge for `custom_response_quality` (see eval_config.yaml)."""

import litellm
from pydantic import BaseModel

# OpenRouter via LiteLLM; needs OPENROUTER_API_KEY.
_JUDGE_MODEL = "openrouter/deepseek/deepseek-v4.1-flash"


class _Verdict(BaseModel):
    score: int  # 1-5
    explanation: str


def evaluate(instance):
    reference = instance.get("reference")
    rubric = (
        "Grade a currency converter's final response from 1 (poor) to 5 "
        "(excellent). Every amount, rate and date must match the tool results in "
        "the agent trace; you don't know current exchange rates yourself."
    )
    prompt = (
        f"{rubric}\n"
        f"User Prompt: {instance.get('prompt', '')}\n"
        f"Final Response: {instance.get('response', '')}\n"
        f"Expected behavior: {reference}\n"
        f"Full Agent Trace: {instance.get('agent_data', '')}\n"
    )
    response = litellm.completion(
        model=_JUDGE_MODEL,
        messages=[{"role": "user", "content": prompt}],
        temperature=0,  # deterministic grading
        response_format=_Verdict,
        num_retries=3,
    )
    text = response.choices[0].message.content or ""
    try:
        verdict = _Verdict.model_validate_json(text)
    except ValueError:  # model returned nothing usable
        return {"score": 0, "explanation": text}
    return {"score": max(1, min(5, verdict.score)), "explanation": verdict.explanation}
