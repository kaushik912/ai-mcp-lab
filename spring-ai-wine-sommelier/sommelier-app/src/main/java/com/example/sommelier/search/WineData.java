package com.example.sommelier.search;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.ai.document.Document;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.dataformat.csv.CsvMapper;
import tools.jackson.dataformat.csv.CsvSchema;

/** Reads the two wine sources: the review CSV (title, description) and the small bundled JSON sample. */
final class WineData {

	/** The CSV has only title and description; the other fields may be null. */
	record Wine(String title, String description, String region, String country, String variety, Integer price) {
	}

	private WineData() {
	}

	static List<Wine> fromJson(byte[] json) {
		return Arrays.asList(JsonMapper.builder().build().readValue(json, Wine[].class));
	}

	static List<Wine> fromCsv(byte[] csv) {
		try (var rows = CsvMapper.builder()
				.build()
				.readerFor(new TypeReference<Map<String, String>>() {
				})
				.with(CsvSchema.emptySchema().withHeader())
				.<Map<String, String>>readValues(csv)) {
			return rows.readAll().stream().map(WineData::wine).distinct().toList();
		}
	}

	private static Wine wine(Map<String, String> row) {
		// Single spaces, so a model that "copies the title exactly" can match it.
		String title = row.get("title").strip().replaceAll("\\s+", " ");
		return new Wine(title, row.get("description").strip(), region(title), null, null, null);
	}

	/**
	 * Titles end with the region in parentheses, sometimes nested:
	 * "... Bianco (Etna)", "... Red (Columbia Valley (WA))".
	 */
	private static String region(String title) {
		if (!title.endsWith(")")) {
			return null;
		}
		int depth = 0;
		for (int i = title.length() - 1; i >= 0; i--) {
			if (title.charAt(i) == ')') {
				depth++;
			}
			else if (title.charAt(i) == '(' && --depth == 0) {
				return title.substring(i + 1, title.length() - 1);
			}
		}
		return null;
	}

	/** The title goes into the TEXT too: only text reaches the RAG prompt, metadata does not. */
	static List<Document> documents(List<Wine> wines) {
		List<Document> documents = new ArrayList<>();
		for (Wine w : wines) {
			var text = new StringBuilder("Title: ").append(w.title());
			if (w.variety() != null) {
				text.append("\nVariety: ").append(w.variety());
			}
			if (w.region() != null) {
				text.append("\nRegion: ").append(w.region());
				if (w.country() != null) {
					text.append(", ").append(w.country());
				}
			}
			text.append("\nReview: ").append(w.description());
			Map<String, Object> metadata = new LinkedHashMap<>();
			metadata.put("title", w.title());
			putIfPresent(metadata, "region", w.region());
			putIfPresent(metadata, "country", w.country());
			putIfPresent(metadata, "variety", w.variety());
			putIfPresent(metadata, "price", w.price());
			documents.add(new Document(text.toString(), metadata));
		}
		return documents;
	}

	private static void putIfPresent(Map<String, Object> metadata, String key, Object value) {
		if (value != null) {
			metadata.put(key, value);
		}
	}
}
