package com.example.advancedrag.ingest;

import java.util.List;

import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;

/** Builds (or loads from the cache) a searchable store for one set of chunks. */
public interface VectorStores {

	VectorStore of(List<Document> chunks);

}
