package com.example.advancedrag.ingest;

import java.io.File;
import java.util.List;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** The only place that knows the concrete store. Everything else uses {@link VectorStore}. */
@Configuration
class VectorStoreConfig {

	private static final Logger log = LoggerFactory.getLogger(VectorStoreConfig.class);

	@Bean
	VectorStores vectorStores(EmbeddingModel embeddingModel, @Value("${rag.vector-store-dir}") String dir) {
		return chunks -> {
			var embeddings = new BatchedEmbeddingModel(embeddingModel);
			SimpleVectorStore store = SimpleVectorStore.builder(embeddings).build();
			// File name carries a content hash, so changed chunks are embedded again.
			String content = chunks.stream().map(Document::getText).collect(Collectors.joining("\u0000"));
			File cache = new File(dir, chunks.size() + "-" + Integer.toHexString(content.hashCode()) + ".json");
			if (cache.exists()) {
				store.load(cache);
				return store;
			}
			embeddings.prefetch(chunks);
			store.add(chunks);
			cache.getParentFile().mkdirs();
			store.save(cache);
			return store;
		};
	}

	/** The store the application searches, built from the configured chunking. */
	@Bean
	VectorStore vectorStore(VectorStores stores, EmbeddingModel embeddingModel, Chunker chunker,
			@Value("${rag.chunking.strategy}") String strategy, @Value("${rag.chunking.size}") int size) {
		List<Document> chunks = chunker.chunks(Chunker.Strategy.valueOf(strategy.toUpperCase()), size);
		try {
			return stores.of(chunks);
		}
		catch (RuntimeException e) {
			log.warn("Ingest failed, store is empty. Is OPENROUTER_API_KEY set? ({})", e.getClass().getSimpleName());
			return SimpleVectorStore.builder(embeddingModel).build();
		}
	}
}
