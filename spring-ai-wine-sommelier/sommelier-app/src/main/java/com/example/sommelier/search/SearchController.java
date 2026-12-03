package com.example.sommelier.search;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
class SearchController {

	private final WineSearch wineSearch;

	SearchController(WineSearch wineSearch) {
		this.wineSearch = wineSearch;
	}

	@GetMapping("/ai/search")
	List<WineSearch.Hit> search(@RequestParam String q,
			@RequestParam(required = false) String region,
			@RequestParam(defaultValue = "3") int topK,
			@RequestParam(defaultValue = "0") double threshold) {
		return wineSearch.search(q, region, topK, threshold);
	}
}
