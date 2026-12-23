"""Grade the latest traces without Google Cloud credentials.

`agents-cli eval grade` needs them even for a local judge, so this runs the
same judge (response_quality.py) over the output of `agents-cli eval generate`.
"""

import json
import sys
from pathlib import Path

from response_quality import evaluate

THRESHOLD = 4  # keep in step with eval_config.yaml

root = Path(__file__).resolve().parents[2]
traces = sorted((root / "artifacts" / "traces").glob("*.json"))
if not traces:
    sys.exit("No traces. Run `agents-cli eval generate` first.")

def reply(case: dict) -> str:
    """The text the user sees. The trace's `responses` also holds hidden thinking."""
    events = case["agent_data"]["turns"][-1]["events"]
    return "".join(
        part["text"]
        for part in events[-1]["content"]["parts"]
        if part.get("text") and not part.get("thought")
    )


cases = json.loads(traces[-1].read_text())["eval_cases"]
scores = []
for case in cases:
    verdict = evaluate(
        {
            "prompt": case["prompt"],
            "response": reply(case),
            "reference": case.get("reference"),
            "agent_data": case.get("agent_data"),
        }
    )
    scores.append(verdict["score"])
    print(f"{case['eval_case_id']}: {verdict['score']}  {verdict['explanation'][:200]}")

# Every case must meet the bar, not just the mean.
passed = min(scores) >= THRESHOLD
mean = sum(scores) / len(scores)
print(f"RESULT: {'PASS' if passed else 'FAIL'} (mean {mean:.2f}, bar {THRESHOLD})")
sys.exit(0 if passed else 1)
