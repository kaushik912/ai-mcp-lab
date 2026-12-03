package com.example.advancedrag.ingest;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Experiment 1: look at the chunks before blaming retrieval. */
@RestController
class IngestController {

	record Chunk(String sections, int tokens, boolean endsMidSentence, String text) {
	}

	record Report(int count, int averageTokens, long endingMidSentence, List<Chunk> chunks) {
	}

	private final Chunker chunker;

	IngestController(Chunker chunker) {
		this.chunker = chunker;
	}

	@GetMapping("/ingest/chunks")
	Report chunks(@RequestParam(defaultValue = "token") String strategy, @RequestParam(defaultValue = "150") int size) {
		var chosen = strategy.equalsIgnoreCase("section") ? Chunker.Strategy.SECTION : Chunker.Strategy.TOKEN;
		List<Chunk> chunks = chunker.chunks(chosen, size).stream().map(d -> {
			String text = d.getText().strip();
			return new Chunk((String) d.getMetadata().get("sections"), chunker.tokens(text), !text.matches("(?s).*[.?!\"|]"),
					text);
		}).toList();
		return new Report(chunks.size(), (int) chunks.stream().mapToInt(Chunk::tokens).average().orElse(0),
				chunks.stream().filter(Chunk::endsMidSentence).count(), chunks);
	}
}
