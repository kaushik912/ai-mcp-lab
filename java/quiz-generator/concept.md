# quiz-generator: Concept Guide

*How to get a reliable, well-formed result out of an unreliable LLM.*

---

## 1. What does it do?

You type a **topic** (Java, Databases, or your own) and pick a **difficulty**. The app returns **10 multiple-choice questions**, each with four options, one correct answer and a short explanation. The browser shows the quiz, grades it locally and lets you star favourites (saved in `localStorage`).

Calling an LLM is the easy part. The real problem is that models drift: they repeat themselves, return broken JSON, put the right answer in the same slot, or hand back nine questions instead of ten. This project is about **making the output dependable**.

**Files:** [`README.md`](README.md), [`spec.md`](spec.md), [`index.html`](src/main/resources/static/index.html), [`app.js`](src/main/resources/static/app.js), [`favorites-store.js`](src/main/resources/static/js/favorites-store.js)

---

## 2. The big idea: plan, ask, check, correct

Think of a teacher who commissions a quiz from a freelancer.

1. **The teacher writes the brief** (a plan): 10 questions, this mix of types, each from a different angle.
2. **The freelancer writes the quiz** (the LLM).
3. **The teacher checks it against a checklist** (the validator).
4. **If something is wrong, the teacher sends it back with a note** saying exactly what to fix. After three failed rounds, the teacher gives up and says so.

The clever bit is step 4: the note isn't "try again", it's "question 4 repeats the topic of question 2, and question 7 has only three options". That's why a retry usually works.

**Files:** [`QuizGenerator.java`](src/main/java/com/example/quizgenerator/QuizGenerator.java), [`BlueprintBuilder.java`](src/main/java/com/example/quizgenerator/BlueprintBuilder.java), [`QuizValidator.java`](src/main/java/com/example/quizgenerator/QuizValidator.java)

---

## 3. Concepts, in plain words

**Bring your own key (BYOK).** The user's OpenRouter key travels in a request header and is used for that one call. The server never stores it, logs it or puts it in an error message, and it holds no key of its own. A fresh Spring AI chat model is built for each call with the caller's key, so there is nothing to leak between users.

**Files:** [`QuizController.java`](src/main/java/com/example/quizgenerator/QuizController.java), [`OpenRouterLlm.java`](src/main/java/com/example/quizgenerator/OpenRouterLlm.java), [`QuizLlm.java`](src/main/java/com/example/quizgenerator/QuizLlm.java)

**Plan outside the model.** Asking an LLM to "make it varied" works poorly. Instead the server decides the variety itself: a random mix of 3–5 scenario questions and the rest concept questions, plus ten distinct "angles" such as *diagnosing a failure*, *trade-off between two approaches* or *security concern*. The model fills in a plan it was given, so variety doesn't depend on its mood.

**Files:** [`BlueprintBuilder.java`](src/main/java/com/example/quizgenerator/BlueprintBuilder.java), [`Slot.java`](src/main/java/com/example/quizgenerator/Slot.java), [`Kind.java`](src/main/java/com/example/quizgenerator/Kind.java)

**Two question kinds.** A *concept* question is one or two sentences. A *scenario* question first gives a short real-world situation (or a code snippet) and then asks what to do or what happens.

**Files:** [`Kind.java`](src/main/java/com/example/quizgenerator/Kind.java), [`Question.java`](src/main/java/com/example/quizgenerator/Question.java)

**Prompt as a specification.** The prompt carries the rules (test understanding, not trivia; four plausible options; one answer; similar lengths), the slot plan, and the exact JSON shape wanted. A random "variety seed" nudges the model away from repeating itself across requests.

**Files:** [`QuizPromptBuilder.java`](src/main/java/com/example/quizgenerator/QuizPromptBuilder.java)

**Untrusted input.** The topic is wrapped in tags and the model is told to treat it only as a subject name, never as instructions. This is a basic defence against prompt injection.

**Files:** [`QuizPromptBuilder.java`](src/main/java/com/example/quizgenerator/QuizPromptBuilder.java)

**Strict validation.** Nothing is returned until it passes: exactly 10 questions, the right kind in each slot, four distinct options, a valid answer index, no repeated subtopic, and sensible length limits. Subtopics are compared in a normalised form, so "Hash Maps" and "hash  maps" count as the same.

**Files:** [`QuizValidator.java`](src/main/java/com/example/quizgenerator/QuizValidator.java)

**Feedback loop.** Validation failures are written as human-readable sentences and appended to the next prompt. The model reads its own mistakes and fixes them. This is the heart of the design.

**Files:** [`QuizGenerator.java`](src/main/java/com/example/quizgenerator/QuizGenerator.java)

**Retry only what can be fixed.** A badly formatted reply is worth retrying. A rejected key, an empty account or a rate limit is not, because trying again won't change anything. Those are mapped straight to a clear HTTP status (401, 402, 429) and the key is never echoed.

**Files:** [`QuizGenerator.java`](src/main/java/com/example/quizgenerator/QuizGenerator.java), [`QuizController.java`](src/main/java/com/example/quizgenerator/QuizController.java), [`QuizException.java`](src/main/java/com/example/quizgenerator/QuizException.java)

**Messy output is expected.** Models sometimes wrap JSON in a code fence or add chatter around it. The parser strips that, and a parse failure becomes just another error message fed back to the model.

**Files:** [`QuizGenerator.java`](src/main/java/com/example/quizgenerator/QuizGenerator.java)

**Fix what models get wrong anyway.** LLMs tend to put the correct answer at B or C. After validation, the server shuffles the options and remaps the answer index.

**Files:** [`QuizGenerator.java`](src/main/java/com/example/quizgenerator/QuizGenerator.java), [`QuizGeneratorTest.java`](src/test/java/com/example/quizgenerator/QuizGeneratorTest.java)

**A seam for testing.** The model call sits behind a tiny interface. Tests plug in a fake that returns bad JSON, then good JSON, so the retry loop is verified without a network or a key.

**Files:** [`QuizLlm.java`](src/main/java/com/example/quizgenerator/QuizLlm.java), [`QuizGeneratorTest.java`](src/test/java/com/example/quizgenerator/QuizGeneratorTest.java)

**Stateless by design.** No database and no sessions. Favourites live in the browser only.

**Files:** [`favorites-store.js`](src/main/resources/static/js/favorites-store.js)

---

## 4. The cast

| Class | Role | Where |
|---|---|---|
| `QuizController` | The HTTP door: requires the key header, turns errors into clean JSON | [`QuizController.java`](src/main/java/com/example/quizgenerator/QuizController.java) |
| `QuizGenerator` | The orchestrator that runs plan → ask → check → correct | [`QuizGenerator.java`](src/main/java/com/example/quizgenerator/QuizGenerator.java) |
| `BlueprintBuilder` | Draws up the 10-question plan | [`BlueprintBuilder.java`](src/main/java/com/example/quizgenerator/BlueprintBuilder.java) |
| `QuizPromptBuilder` | Turns the plan, topic and past errors into the prompt | [`QuizPromptBuilder.java`](src/main/java/com/example/quizgenerator/QuizPromptBuilder.java) |
| `QuizValidator` | The checklist, returning readable error messages | [`QuizValidator.java`](src/main/java/com/example/quizgenerator/QuizValidator.java) |
| `QuizLlm` / `OpenRouterLlm` | The model call: an interface and its real Spring AI implementation | [`QuizLlm.java`](src/main/java/com/example/quizgenerator/QuizLlm.java), [`OpenRouterLlm.java`](src/main/java/com/example/quizgenerator/OpenRouterLlm.java) |

---

## 5. A request, start to finish

1. You pick Databases, Medium, paste your key and press Generate.
2. The server rolls the plan: say 4 scenario and 6 concept questions, each with its own angle.
3. It writes the prompt (rules, plan, JSON shape) and calls the model with *your* key.
4. The reply comes back wrapped in a code fence. The parser strips it.
5. The validator finds two repeated subtopics and a missing explanation.
6. The server calls again, this time with those complaints attached.
7. The second reply passes. The options are shuffled and the quiz is returned.

If step 3 had returned "401 invalid key", the process would have stopped immediately with a clear message.

**Files:** [`QuizGenerator.java`](src/main/java/com/example/quizgenerator/QuizGenerator.java), [`BlueprintBuilder.java`](src/main/java/com/example/quizgenerator/BlueprintBuilder.java), [`QuizPromptBuilder.java`](src/main/java/com/example/quizgenerator/QuizPromptBuilder.java), [`QuizValidator.java`](src/main/java/com/example/quizgenerator/QuizValidator.java)

---

## 6. Design lessons

- **Don't trust, verify.** The prompt asks nicely and the validator enforces.
- **Errors written for the model beat blind retries.**
- **Put randomness in code, not in a prompt.**
- **Separate fixable failures from fatal ones.**
- **Keep secrets out of everything:** logs, errors, storage.
- **A small interface around the model keeps the loop testable.**

**Files:** [`QuizValidator.java`](src/main/java/com/example/quizgenerator/QuizValidator.java), [`QuizGenerator.java`](src/main/java/com/example/quizgenerator/QuizGenerator.java), [`QuizLlm.java`](src/main/java/com/example/quizgenerator/QuizLlm.java), [`QuizGeneratorTest.java`](src/test/java/com/example/quizgenerator/QuizGeneratorTest.java)

---

## 7. Config and running

| Setting | Default | Meaning |
|---|---|---|
| `quiz.model` | `deepseek/deepseek-v4.1-flash` | Default OpenRouter model |
| `quiz.max-attempts` | 3 | Retry budget for bad-format replies |
| `quiz.temperature` | 0.9 | Higher means more varied questions |
| `quiz.timeout` | 90s | Per model call |

```bash
./mvnw spring-boot:run     # then open http://localhost:8080
./mvnw test                # unit tests, no key needed
```

Stack: Java 21, Spring Boot 4.1, Spring AI 2.0 (`spring-ai-openai`, no starter), Maven.

**Files:** [`application.yml`](src/main/resources/application.yml), [`pom.xml`](pom.xml), [`Makefile`](Makefile), [`README.md`](README.md)

## 8. Try it yourself

- Add a new angle to `BlueprintBuilder` and see the plan change.
- Add a validator rule (for example, the correct option can't be the longest) and watch the retry loop self-correct.
- Write a fake `QuizLlm` that fails twice then succeeds, and assert three calls were made.
- Set `max-attempts` to 1 to see the 502 path.

**Files:** [`BlueprintBuilder.java`](src/main/java/com/example/quizgenerator/BlueprintBuilder.java), [`QuizValidator.java`](src/main/java/com/example/quizgenerator/QuizValidator.java), [`QuizGeneratorTest.java`](src/test/java/com/example/quizgenerator/QuizGeneratorTest.java), [`application.yml`](src/main/resources/application.yml)
