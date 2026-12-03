package com.example.sommelier.search;

import java.util.List;

import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.stereotype.Service;

/** Concept: semantic search with a metadata filter. */
@Service
public class WineSearch {

	public record Hit(String title, String text, Double score) {
	}

	private final VectorStore vectorStore;

	WineSearch(VectorStore vectorStore) {
		this.vectorStore = vectorStore;
	}

	public List<Hit> search(String query, String region, int topK, double threshold) {
		var request = SearchRequest.builder()
				.query(query)
				.topK(Math.clamp(topK, 1, 10))
				.similarityThreshold(Math.clamp(threshold, 0.0, 1.0));
		if (region != null && !region.isBlank()) {
			// Built as an expression tree: user input is a VALUE, never parsed as filter syntax.
			request.filterExpression(new FilterExpressionBuilder().eq("region", region).build());
		}
		return vectorStore.similaritySearch(request.build())
				.stream()
				.map(d -> new Hit(String.valueOf(d.getMetadata().get("title")), d.getText(), d.getScore()))
				.toList();
	}
}
