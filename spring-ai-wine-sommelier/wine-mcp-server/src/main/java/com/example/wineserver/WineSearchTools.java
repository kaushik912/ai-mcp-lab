package com.example.wineserver;

import java.util.List;

import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Component;

/** Read-only MCP tool. The description is what the client's model uses to decide to call it. */
@Component
public class WineSearchTools {

	static final int MAX_TOP_K = 5;

	private final VectorStore vectorStore;

	WineSearchTools(VectorStore vectorStore) {
		this.vectorStore = vectorStore;
	}

	@McpTool(name = "WineSearch", description = "Semantic search over wine reviews. Returns matching wines with title, region and review.")
	public List<String> search(
			@McpToolParam(description = "What kind of wine to look for", required = true) String query,
			@McpToolParam(description = "How many results, 1 to 5", required = false) Integer topK) {
		if (query == null || query.isBlank()) {
			return List.of();
		}
		int k = topK == null ? 3 : Math.clamp(topK, 1, MAX_TOP_K);
		return vectorStore.similaritySearch(SearchRequest.builder().query(query).topK(k).build())
				.stream()
				.map(d -> d.getText())
				.toList();
	}
}
