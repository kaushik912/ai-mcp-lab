# Sample use cases to try

1. **Structured answers:** ask for a country's capital and get back
   `{"capital": "Paris"}`, not free text.
2. **Web research:** "Who won the most recent FIFA World Cup? Cite a source."
3. **Fact-checker:** give it "Q: Capital of Australia? A: Sydney." One agent
   checks each claim, a second corrects the answer with minimal edits.
4. **Model-call logging:** record each user message and model reply using
   before and after callbacks.
