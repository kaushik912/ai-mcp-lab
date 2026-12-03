# Chunking strategies

| Strategy | How it cuts | Use when | Weakness |
|---|---|---|---|
| **Fixed size** | every N tokens or characters | quick start, unstructured text | splits sentences and headings |
| **Fixed + overlap** | same, repeating the previous tail | facts often cross boundaries | more chunks, near-duplicates |
| **Sentence / paragraph** | packs whole sentences or paragraphs up to N | prose | uneven sizes |
| **Recursive** | tries paragraph, then line, sentence, word | good general default | blind to meaning |
| **Structure-based** | by headings, sections, Markdown, HTML, code functions | well-formatted docs | needs clean structure; big sections need re-splitting |
| **Semantic** | cuts where embedding similarity between sentences drops | long text without headings, shifting topics | extra embedding cost, tuning |
| **LLM-based** | model decides the splits | messy, high-value documents | costly, slow |
| **Small-to-big** (parent-child) | search small chunks, send the parent | need precise search and full context | more bookkeeping |
| **Contextual** | adds title, heading or short summary to each chunk | chunks unclear on their own | longer chunks; summaries cost calls |
| **Table-aware** | keeps tables whole, or repeats the header per row group | PDFs with tables | extraction is fiddly |

## In this project

Fixed size (80 / 150 / 300 tokens) and structure-based (one chunk per section, the default).

Search results on 36 answerable questions ([baseline.md](baseline.md)):

| | hit@1 | all@8 |
|---|---|---|
| Token 150 | 0.61 | 0.83 |
| Section | 0.83 | 1.00 |

- Fixed size also cut headings in half (`MED-3.2` became a chunk starting `2 Accommodation`).
- The comparison favours sections partly because this handbook is very clean.

## Overlap

Repeats the end of one chunk at the start of the next, so a fact on a boundary stays whole.

Not used here. The `TokenTextSplitter` builder in Spring AI 2.0.1 has no overlap setting, but it can be added:

| Idea | How | Trade-off |
|---|---|---|
| Own splitter | extend `TextSplitter`, slide a window | handle token counting and sentence edges yourself |
| Post-process | prefix each chunk with the tail of the previous one | chunks grow beyond the target size |
| Sentence overlap | repeat the last 1-2 sentences | no half sentences |
| Other library | LangChain4j splitters take an overlap size | extra dependency |

## How to choose

1. Has headings? Split by structure.
2. No structure? Recursive, with 10-20% overlap.
3. Chunks lack context? Add headings, or small-to-big.
4. Still weak? Try semantic.
5. **Measure on your own questions** each time.

**Size trade-off:** small chunks search precisely but lose context; large ones keep context but blur the embedding
and cost more tokens.

## Interview line

"There's no best strategy. I start with the document's structure, test on a question set, and change one thing at
a time."
