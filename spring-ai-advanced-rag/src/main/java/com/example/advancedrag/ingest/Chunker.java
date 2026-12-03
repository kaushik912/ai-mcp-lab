package com.example.advancedrag.ingest;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.ai.document.Document;
import org.springframework.ai.tokenizer.JTokkitTokenCountEstimator;
import org.springframework.ai.tokenizer.TokenCountEstimator;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.stereotype.Component;

/** Concept: chunking. The same text cut two ways. */
@Component
public class Chunker {

	public enum Strategy {

		/** Fixed token budget, ignoring structure. */
		TOKEN,
		/** One chunk per numbered section. */
		SECTION

	}

	private final Handbook handbook;

	private final TokenCountEstimator tokens = new JTokkitTokenCountEstimator();

	Chunker(Handbook handbook) {
		this.handbook = handbook;
	}

	public int tokens(String text) {
		return tokens.estimate(text);
	}

	public List<Document> chunks(Strategy strategy, int size) {
		if (strategy == Strategy.SECTION) {
			return handbook.sections()
					.stream()
					.map(s -> new Document(s.text(), Map.<String, Object>of("sections", s.id(), "chapter", s.chapter())))
					.toList();
		}
		String whole = handbook.sections().stream().map(Handbook.Section::text).collect(Collectors.joining("\n"));
		var splitter = TokenTextSplitter.builder()
				.withChunkSize(Math.clamp(size, 50, 1000))
				.withMinChunkSizeChars(100)
				.withMinChunkLengthToEmbed(5)
				.withKeepSeparator(true)
				.build();
		return label(whole, splitter.split(new Document(whole)));
	}

	/** Records which sections each token chunk touches, by locating it in the original text. */
	private List<Document> label(String whole, List<Document> chunks) {
		Map<Integer, String> starts = new LinkedHashMap<>();
		int offset = 0;
		for (Handbook.Section s : handbook.sections()) {
			starts.put(offset, s.id());
			offset += squash(s.text()).length();
		}
		String squashed = squash(whole);
		List<Document> labelled = new ArrayList<>();
		int cursor = 0;
		for (Document chunk : chunks) {
			String text = squash(chunk.getText());
			int from = squashed.indexOf(text, cursor);
			if (from < 0) {
				throw new IllegalStateException("chunk not found in source text");
			}
			cursor = from + text.length();
			List<String> ids = new ArrayList<>();
			String open = null;
			for (var entry : starts.entrySet()) {
				if (entry.getKey() <= from) {
					open = entry.getValue();
				}
				else if (entry.getKey() < cursor) {
					ids.add(entry.getValue());
				}
			}
			ids.addFirst(open);
			labelled.add(new Document(chunk.getText(), Map.<String, Object>of("sections", String.join(",", ids),
					"chapter", open.substring(0, 3))));
		}
		return labelled;
	}

	private static String squash(String text) {
		return text.replaceAll("\\s+", "");
	}
}
