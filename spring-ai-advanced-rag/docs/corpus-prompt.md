# Prompts: generate the fictional corpus

Corpus: **one book**, "Employee Benefits Handbook", for an invented employer and insurer.

Why insurance: several plans answer the same question differently. Plain vector search often ranks a
plausible wrong plan above the right one, or returns only one plan when several apply. That gives reranking,
query rewrite and multi-query something to fix.

## How to use

| Step | Prompt | Session | Save reply as |
|---|---|---|---|
| 1 | Fact ledger | new chat | `corpus/ledger.md` |
| 2 | Chapter (run 6 times) | same chat as step 1 | append each reply, in order, to `corpus/book.md` |
| 3 | Questions | **new chat**, attach the ledger and the book | `eval/questions.json` |

Use a strong model. One chapter per reply, otherwise the output gets cut or thinned.
Do not paste any real policy document into these chats.

## Prompt 1: fact ledger

```text
You are designing a test corpus for evaluating a retrieval (RAG) system, in particular rerankers.

Invent an employer, an insurer, a claims administrator and a currency called "crowns" (CR). Everything must
be fictitious: no real companies, insurers, people, laws, phone numbers, emails or web addresses.

One book, "Employee Benefits Handbook", will be written from your ledger, in six chapters:
- MED: base medical plan (members, hospitalization, room limits, maternity, waiting periods, sub-limits)
- TOP: voluntary top-up plan (options, premiums, deductible, when it pays, enrolment windows)
- OPD: outpatient plan (consultation, diagnostics, dental, vision, who is covered)
- ACC: accident, life and critical illness cover (benefit multiples, disability, listed illnesses)
- CLM: claims (cashless, reimbursement, deadlines, document checklists, escalation by role, not by person)
- CIR: exclusions, followed by dated circulars that change limits or rules in earlier chapters

Produce a FACT LEDGER of 30 target facts. A target fact is something an employee would ask about.
For each give:
- id: F01..F30
- fact: one precise statement with a concrete value (amount, days, percentage, who, condition)
- home: section ID where the correct answer lives, e.g. MED-4.2
- trap: one of the types below
- distractors: 3 to 5 passages that look relevant to the same question but give a wrong or non-applicable
  answer. For each: the section ID, the wrong value, and WHY it does not apply.

Trap types, about equally often:
1. superseded: an older limit is stated at length; a short later circular changes it
2. wrong plan: the same benefit has different rules in MED, TOP, OPD and ACC
3. wrong member: different rules for employee, spouse, child, parent, new joiner
4. exception elsewhere: a benefit is described in one chapter, the exclusion or condition is in another
5. topic bait: a summary, FAQ or introduction repeats the question's words but does not answer it
6. vocabulary gap: the correct passage uses formal terms ("domiciliary", "ambulatory") for everyday words
7. split answer: needs two or three sections combined (limit + co-payment + waiting period)
8. negation: "not payable unless...", while nearby text describes the payable case

Also list:
- 8 OPEN topics: a question that does not name a plan and has a different valid rule in 2 or more plans.
  Give every plan's rule and section ID.
- 6 UNANSWERABLE topics: things an employee would ask that the book discusses around but never states.

Rules:
- Prefer counter-intuitive values, so common knowledge about insurance guesses wrong.
- Apart from OPEN topics, every question must have exactly one defensible answer. The reason a distractor
  does not apply must be stated in the book, not only in this ledger.
- Keep values consistent. Finish with a table of all numbers used, to show there are no accidental conflicts.
```

## Prompt 2: chapters (send six times: MED, TOP, OPD, ACC, CLM, CIR)

```text
Now write chapter MED of the book in full, in Markdown. (Later: TOP, OPD, ACC, CLM, then CIR.)

Requirements:
- 2,000 to 2,500 words. Do not summarise, abbreviate or write "and so on".
- Start with "# <chapter title>". Numbered sections with stable IDs: "## MED-4.2 Room limits".
  About 18 sections, of uneven length: some 40 words, some 400.
- Plant every target fact, distractor and open-topic rule that the ledger assigns to this chapter,
  exactly as specified.
- Do NOT flag which passage is correct. No "note: this differs", no mention of tests, traps or the ledger.
- A rule often depends on context stated in a heading or an earlier paragraph (which plan, which member),
  as real policy documents do.
- Write like a real benefits document: dry, repetitive in places, cross-references by section ID, benefit
  tables with similar columns, definitions, exclusions, boilerplate.
- Correct passages must not be the best-written or most keyword-rich ones. Some should be a single sentence
  or one table row inside a long section.
- Never state the unanswerable topics.
- Invent nothing that contradicts the ledger.

End after the last section of the chapter, with no commentary.
```

## Prompt 3: questions (new chat, attach the ledger and the book)

```text
Write an evaluation set for the attached book. Output only JSON: an array of 40 objects.

{
  "id": "Q01",
  "question": "how a real employee would type it",
  "trap": "superseded | wrong plan | wrong member | exception elsewhere | topic bait | vocabulary gap | split answer | negation | open | unanswerable | easy",
  "expected_sections": ["MED-4.2"],
  "distractor_sections": ["MED-4.1", "CIR-2.3"],
  "answer": "one sentence, or one per plan for open questions",
  "must_include": ["exact short strings a complete answer contains"],
  "must_not_include": ["wrong values from distractors"],
  "evidence": "verbatim quote from each expected section"
}

Mix: 24 trap questions across all types, 8 open, 4 unanswerable (expected_sections empty), 4 easy controls.

Rules:
- Verify every answer against the book, not just the ledger. If they disagree, or a non-open question has
  two defensible answers, drop it and write another.
- A non-open question names the plan or member, unless only one section can govern it.
- An open question names no plan. expected_sections lists every plan section that applies.
- Do not copy the wording of the answering passage. Avoid section IDs and rare terms from it.
- Use informal phrasing in about a third of the questions, including a few typos.
- A question must be answerable on its own, with no earlier conversation.
- must_not_include must not be a substring of the correct answer, and stays empty for open questions.
```

## After generation

Check before running any retrieval:

| Check | How |
|---|---|
| Every `evidence` quote exists in its section | script (phase 2) |
| Book is about 15k tokens or more | count |
| 10 random questions have the stated answer, and open ones list every applicable plan | read by hand |
| No giveaway wording ("note", "trap", "outdated") | search |
| No real names, contacts or web addresses | search and read |

Then freeze the book and about 10 held-out questions, never used while tuning. Fix only real errors, never
to improve a score.

## When an answer is wrong

| Check, in order | Problem | Fix |
|---|---|---|
| Is the given answer also valid? | ambiguous question | reword, or mark as open |
| Expected section not retrieved (top 8) | search | rewrite, multi-query, chunking, chapter and heading inside chunk text |
| Retrieved, not in top 3 | ranking | reranker |
| In the prompt, ignored | generation | label chunks with plan and section; state circular precedence |
| Open question, only one plan answered | coverage | multi-query, larger top-k, ask for every applicable plan |

## Limits

- Reranking gain is not guaranteed: if naive hit@3 is above about 0.9, add more `wrong plan` and
  `superseded` distractors **before** comparing variants, and record that the book was revised.
- A corpus built from traps overstates how much reranking helps on ordinary documents.
