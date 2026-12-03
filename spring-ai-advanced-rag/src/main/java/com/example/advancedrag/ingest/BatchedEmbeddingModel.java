package com.example.advancedrag.ingest;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;

/** SimpleVectorStore embeds one document per request. This embeds them in batches up front. */
class BatchedEmbeddingModel implements EmbeddingModel {

	private static final int BATCH = 100;

	private final EmbeddingModel delegate;

	private final Map<String, float[]> prefetched = new ConcurrentHashMap<>();

	BatchedEmbeddingModel(EmbeddingModel delegate) {
		this.delegate = delegate;
	}

	void prefetch(List<Document> documents) {
		for (int from = 0; from < documents.size(); from += BATCH) {
			var batch = documents.subList(from, Math.min(from + BATCH, documents.size()));
			List<float[]> vectors = delegate.embed(batch.stream().map(Document::getText).toList());
			for (int i = 0; i < batch.size(); i++) {
				prefetched.put(batch.get(i).getId(), vectors.get(i));
			}
		}
	}

	@Override
	public float[] embed(Document document) {
		float[] vector = prefetched.remove(document.getId());
		return vector != null ? vector : delegate.embed(document);
	}

	@Override
	public EmbeddingResponse call(EmbeddingRequest request) {
		return delegate.call(request);
	}

	@Override
	public int dimensions() {
		return delegate.dimensions();
	}
}
