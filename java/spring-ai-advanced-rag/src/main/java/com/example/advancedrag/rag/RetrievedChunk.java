package com.example.advancedrag.rag;

import java.util.List;
import java.util.stream.IntStream;

import org.springframework.ai.document.Document;

/**
 * Debug view of retrieval, built in code from what the pipeline handled, so nothing here depends on the model.
 * It lists every candidate, not only those sent: a right chunk with {@code sent=false} is a ranking problem, a
 * missing one is a search or chunking problem.
 *
 * @param rank position in the final order
 * @param searchRank position as search returned it; differs from {@code rank} after reranking
 * @param score similarity from search
 * @param sent whether the chunk reached the answering model
 */
public record RetrievedChunk(int rank, int searchRank, String sections, Double score, boolean sent, String text) {

	public static List<RetrievedChunk> of(List<Document> searchOrder, List<Document> finalOrder, int sentCount) {
		return IntStream.range(0, finalOrder.size()).mapToObj(i -> {
			Document d = finalOrder.get(i);
			return new RetrievedChunk(i + 1, searchOrder.indexOf(d) + 1, String.valueOf(d.getMetadata().get("sections")),
					d.getScore(), i < sentCount, d.getText());
		}).toList();
	}
}
