package com.example.sommelier.search;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;

/** The only place that knows the concrete store. Everything else uses {@link VectorStore}. */
@Configuration
class VectorStoreConfig {

	private static final Logger log = LoggerFactory.getLogger(VectorStoreConfig.class);

	@Bean
	VectorStore vectorStore(EmbeddingModel embeddingModel, @Value("${app.vector-store-dir}") String dir,
			@Value("${app.wine-csv:}") String csv) throws IOException {
		boolean useCsv = !csv.isBlank() && Files.isRegularFile(Path.of(csv));
		byte[] data;
		if (useCsv) {
			data = Files.readAllBytes(Path.of(csv));
		}
		else {
			try (InputStream in = new ClassPathResource("wines.json").getInputStream()) {
				data = in.readAllBytes();
			}
		}
		log.info("Wine source: {}", useCsv ? csv : "bundled sample wines.json");

		var embeddings = new BatchedEmbeddingModel(embeddingModel);
		SimpleVectorStore store = SimpleVectorStore.builder(embeddings).build();
		// File name carries a data hash, so changing the data re-embeds.
		File cache = new File(dir, "wines-" + Integer.toHexString(Arrays.hashCode(data)) + ".json");
		if (cache.exists()) {
			store.load(cache);
			return store;
		}
		try {
			List<Document> documents = WineData.documents(useCsv ? WineData.fromCsv(data) : WineData.fromJson(data));
			embeddings.prefetch(documents);
			store.add(documents);
			cache.getParentFile().mkdirs();
			store.save(cache);
		}
		catch (RuntimeException e) {
			log.warn("Ingest failed, store is empty. Is OPENROUTER_API_KEY set? ({})", e.getClass().getSimpleName());
		}
		return store;
	}
}
