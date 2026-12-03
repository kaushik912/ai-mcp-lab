package com.example.sommelier.tools;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import com.example.sommelier.search.WineSearch;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

/** One instance per request, so it can remember which wines the model was actually shown. */
public class WineSearchTool {

	private final WineSearch wineSearch;

	private final Set<String> seenTitles = new LinkedHashSet<>();

	public WineSearchTool(WineSearch wineSearch) {
		this.wineSearch = wineSearch;
	}

	@Tool(description = "Search the wine cellar by taste, aroma, grape or food pairing")
	public synchronized List<String> wineSearch(@ToolParam(description = "What kind of wine to look for") String query) {
		return wineSearch.search(query, null, 3, 0.0).stream().map(hit -> {
			seenTitles.add(hit.title());
			return hit.text();
		}).toList();
	}

	public synchronized Set<String> seenTitles() {
		return Set.copyOf(seenTitles);
	}
}
