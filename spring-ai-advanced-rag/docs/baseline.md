# Baseline: naive RAG

Recorded 3 December 2026, before any improvement. Regenerate with `make eval` (`target/eval-report.md`,
answers in `target/eval-answers.md`). One run; treat differences of one or two questions as noise.

## Retrieval, 36 answerable questions

| Chunking | chunks | evidence lost to chunking | hit@1 | hit@3 | MRR@8 | coverage@3 | all@8 | tokens in top 3 |
|---|---|---|---|---|---|---|---|---|
| token 80 | 119 | 1 | 0.64 | 0.86 | 0.76 | 0.77 | 0.92 | 217 |
| token 150 (app default at the time) | 61 | 2 | 0.61 | 0.86 | 0.73 | 0.75 | 0.83 | 431 |
| token 300 | 30 | 1 | 0.53 | 0.81 | 0.69 | 0.69 | 0.86 | 864 |
| section | 170 | 0 | **0.83** | **0.94** | **0.90** | **0.88** | **1.00** | **176** |

| Column | Meaning |
|---|---|
| hit@k | at least one expected quote is in the top k chunks |
| MRR@8 | 1 / rank of the first expected quote, averaged |
| coverage@3 | share of the expected quotes in the top 3 (matters for split and open questions) |
| all@8 | every expected quote is in the top 8 |
| evidence lost | quotes cut across two chunks, so no chunk holds them |

Section chunking wins on every column while sending fewer tokens. The book has clean numbered headings,
so this flatters it; a document without them would not offer the choice.

## Answers, token 150, top 3

| Questions | with retrieval | closed book |
|---|---|---|
| answerable (36) | 23 | 0 |
| of which held out (10) | 6 | 0 |
| unanswerable (4): says "I don't know" | 4 | 4 |

Closed book scoring 0 shows the facts cannot be guessed.

## Where it fails

- **Open questions** are the weak spot: coverage@3 is 0.52 at token 150. With only 3 chunks, a question with
  3-4 applicable plans usually gets a partial answer.
- Several wrong answers are "I don't know": the right chunk was not in the top 3.

## What it means for the next phase

| Observation | Consequence |
|---|---|
| all@8 is 0.83 at token 150, hit@1 0.61 | a reranker over 8 candidates has room to help, but cannot exceed all@8 |
| section hit@3 is 0.94 | little headroom on hit@3 there; judge on hit@1, coverage@3 and answers |
| open questions need 3-4 sections | multi-query and a larger top-k are worth measuring separately |

Measure each later technique on **both** token 150 and section chunking. Gains over token 150 alone would
overstate a technique that better chunking provides for free.

## Similarity threshold (measured, not implemented)

Today no endpoint sets one: the nearest chunks are sent however weak they are.

Measured 3 December 2026 with a one-off script (not part of the project, so `make eval` does not regenerate
this): cosine similarity, `openai/text-embedding-3-small`, 40 questions plus 5 off-topic ones (weather, cake,
and the like).

| Top or relevant chunk, score range | token 150 | section |
|---|---|---|
| chunk holding the evidence (min / median / max) | 0.32 / 0.50 / 0.69 | 0.39 / 0.55 / 0.72 |
| best wrong chunk, answerable questions | 0.39 / 0.52 / 0.69 | 0.35 / 0.52 / 0.67 |
| unanswerable questions (4) | 0.47 - 0.56 | 0.49 - 0.58 |
| off-topic questions (5) | 0.02 - 0.14 | 0.06 - 0.14 |

| Threshold, token 150 | evidence in top 3 (tuning, held out) | answerable left with nothing | off topic blocked | unanswerable blocked |
|---|---|---|---|---|
| none | 29/40, 10/16 | 0/36 | 0/5 | 0/4 |
| 0.30 | 29/40, 10/16 | 0/36 | 5/5 | 0/4 |
| 0.45 | 27/40, 10/16 | 2/36 | 5/5 | 0/4 |
| 0.50 | 18/40, 8/16 | 8/36 | 5/5 | 2/4 |
| 0.75 | 0/40, 0/16 | 36/36 | 5/5 | 4/4 |

- **Suggested value: 0.30.** Blocks the off-topic questions and loses no evidence, on both chunkings.
- It is a junk filter only. Right and wrong chunks overlap, and unanswerable questions score like real ones,
  so the "I don't know" instruction is still needed.
- There is no general rule such as "75% or above": here that removes everything.
- Small sample. Measure again after changing the embedding model, chunking or corpus.
- If implemented: a `rag.similarity-threshold` property on every endpoint; nothing passing means "I don't know".

## Changes to the question set after a first run

Two grading rules demanded details the question never asked for, and were loosened: Q12 (now requires "no",
not "24 hours") and Q40 (no longer requires "700"). Q40 is a held-out question. This moved the answer score
from 22 to 23 of 36. No document text was changed.

## Known limits

- Keyword grading is crude. Check `target/eval-answers.md` before trusting a single failure.
- Corpus, questions and code were written by the same assistant.
- The corpus is built from traps and is small (about 9,700 tokens by a characters/4 estimate).
