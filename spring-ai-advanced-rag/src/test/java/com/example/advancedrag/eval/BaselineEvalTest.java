package com.example.advancedrag.eval;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;
import java.util.stream.Collectors;

import com.example.advancedrag.ingest.Chunker;
import com.example.advancedrag.ingest.VectorStores;
import com.example.advancedrag.rag.NaiveRag;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/** Real models. Measures; asserts only that the run was complete, because no number is a pass mark yet. */
@Tag("eval")
@SpringBootTest
class BaselineEvalTest {

	record Variant(String name, Chunker.Strategy strategy, int size) {
	}

	record Scored(EvalSupport.Question question, EvalSupport.Ranks ranks, int topTokens) {
	}

	record Answered(EvalSupport.Question question, String rag, String closed) {
	}

	private static final List<Variant> VARIANTS = List.of(new Variant("token 80", Chunker.Strategy.TOKEN, 80),
			new Variant("token 150", Chunker.Strategy.TOKEN, 150), new Variant("token 300", Chunker.Strategy.TOKEN, 300),
			new Variant("section", Chunker.Strategy.SECTION, 0));

	@Autowired
	Chunker chunker;

	@Autowired
	VectorStores stores;

	@Autowired
	NaiveRag naive;

	@Autowired
	ChatClient.Builder builder;

	private final StringBuilder report = new StringBuilder("# Baseline evaluation\n");

	@Test
	void baseline() throws Exception {
		var questions = EvalSupport.questions();
		retrieval(questions.stream().filter(q -> !q.expected_sections().isEmpty()).toList());
		answers(questions);
		Files.writeString(Path.of("target/eval-report.md"), report);
		System.out.println(report);
	}

	private void retrieval(List<EvalSupport.Question> questions) {
		report.append("""

				## Retrieval (answerable questions)

				| Variant | Set | n | chunks | evidence lost to chunking | hit@1 | hit@3 | MRR@8 | coverage@3 | all@8 | tokens in top 3 |
				|---|---|---|---|---|---|---|---|---|---|---|
				""");
		var traps = new StringBuilder();
		for (Variant v : VARIANTS) {
			List<Document> chunks = chunker.chunks(v.strategy(), v.size());
			VectorStore store = stores.of(chunks);
			List<String> texts = chunks.stream().map(Document::getText).toList();
			List<Scored> scored = questions.stream().map(q -> {
				List<String> top = store.similaritySearch(SearchRequest.builder().query(q.question()).topK(8).build())
						.stream()
						.map(Document::getText)
						.toList();
				return new Scored(q, EvalSupport.ranks(q.evidence(), top),
						top.stream().limit(3).mapToInt(chunker::tokens).sum());
			}).toList();
			assertThat(scored).hasSameSizeAs(questions);
			for (var set : sets().entrySet()) {
				List<Scored> part = scored.stream().filter(s -> set.getValue().test(s.question())).toList();
				long lost = EvalSupport.ranks(part.stream().flatMap(s -> s.question().evidence().stream()).toList(), texts)
						.ranks()
						.stream()
						.filter(r -> r == 0)
						.count();
				report.append(row(v.name(), set.getKey(), part.size(), chunks.size(), lost,
						mean(part, s -> s.ranks().anyWithin(1) ? 1 : 0), mean(part, s -> s.ranks().anyWithin(3) ? 1 : 0),
						mean(part, s -> s.ranks().reciprocalRank()), mean(part, s -> s.ranks().coverage(3)),
						mean(part, s -> s.ranks().allWithin(8) ? 1 : 0), Math.round(mean(part, s -> s.topTokens()))));
			}
			traps.append("\n### ").append(v.name()).append("\n\n| Trap | n | hit@3 | coverage@3 | missed in top 3 |\n|---|---|---|---|---|\n");
			scored.stream()
					.collect(Collectors.groupingBy(s -> s.question().trap(), LinkedHashMap::new, Collectors.toList()))
					.forEach((trap, part) -> traps.append(row(trap, part.size(),
							mean(part, s -> s.ranks().anyWithin(3) ? 1 : 0), mean(part, s -> s.ranks().coverage(3)),
							part.stream()
									.filter(s -> !s.ranks().allWithin(3))
									.map(s -> s.question().id())
									.collect(Collectors.joining(" ")))));
		}
		report.append("\n## Retrieval by trap\n").append(traps);
	}

	private void answers(List<EvalSupport.Question> questions) throws Exception {
		ChatClient closedBook = builder.defaultSystem("""
				You answer questions about the Quillmarrow Systems employee benefits handbook. Be brief.
				If you do not know the answer, reply "I don't know".
				""").build();
		List<Callable<Answered>> calls = questions.stream()
				.<Callable<Answered>>map(q -> () -> new Answered(q, naive.ask(q.question()).answer(),
						closedBook.prompt().user(q.question()).call().content()))
				.toList();
		List<Answered> answered = new ArrayList<>();
		try (var pool = Executors.newFixedThreadPool(6)) {
			for (var future : pool.invokeAll(calls)) {
				answered.add(future.get());
			}
		}
		report.append("""

				## Answers (app default chunking, top 3)

				Answerable: pass = every `must_include` present. Unanswerable: pass = "I don't know".

				| Set | n | with retrieval | no retrieval (closed book) |
				|---|---|---|---|
				""");
		for (var set : sets().entrySet()) {
			List<Answered> part = answered.stream()
					.filter(a -> !a.question().expected_sections().isEmpty() && set.getValue().test(a.question()))
					.toList();
			report.append(row("answerable, " + set.getKey(), part.size(), count(part, a -> passes(a.question(), a.rag())),
					count(part, a -> passes(a.question(), a.closed()))));
		}
		List<Answered> unknown = answered.stream().filter(a -> a.question().expected_sections().isEmpty()).toList();
		report.append(row("unanswerable", unknown.size(), count(unknown, a -> EvalSupport.saysUnknown(a.rag())),
				count(unknown, a -> EvalSupport.saysUnknown(a.closed()))));

		var details = new StringBuilder("# Answers\n");
		for (Answered a : answered) {
			var q = a.question();
			boolean pass = q.expected_sections().isEmpty() ? EvalSupport.saysUnknown(a.rag()) : passes(q, a.rag());
			List<String> flagged = q.must_not_include().stream().filter(m -> EvalSupport.mentions(a.rag(), m)).toList();
			details.append("\n## ").append(q.id()).append(pass ? " pass" : " FAIL").append(" (").append(q.trap())
					.append(flagged.isEmpty() ? ")" : ") review, mentions " + flagged)
					.append("\n\nQ: ").append(q.question()).append("\n\nExpected: ").append(q.answer())
					.append("\n\nWith retrieval: ").append(a.rag()).append("\n\nClosed book: ").append(a.closed())
					.append('\n');
		}
		Files.writeString(Path.of("target/eval-answers.md"), details);
	}

	private static boolean passes(EvalSupport.Question q, String answer) {
		return q.must_include().stream().allMatch(m -> EvalSupport.mentions(answer, m));
	}

	private static Map<String, Predicate<EvalSupport.Question>> sets() {
		Map<String, Predicate<EvalSupport.Question>> sets = new LinkedHashMap<>();
		sets.put("tuning", q -> !q.held_out());
		sets.put("held out", q -> q.held_out());
		sets.put("all", q -> true);
		return sets;
	}

	private static <T> double mean(List<T> items, ToDoubleFunction<T> value) {
		return items.stream().mapToDouble(value).average().orElse(0);
	}

	private static <T> long count(List<T> items, Predicate<T> test) {
		return items.stream().filter(test).count();
	}

	private static String row(Object... cells) {
		Function<Object, String> format = c -> c instanceof Double d ? String.format(Locale.ROOT, "%.2f", d)
				: String.valueOf(c);
		return java.util.Arrays.stream(cells).map(format).collect(Collectors.joining(" | ", "| ", " |\n"));
	}
}
