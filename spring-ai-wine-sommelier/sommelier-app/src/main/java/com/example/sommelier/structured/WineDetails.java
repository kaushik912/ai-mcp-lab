package com.example.sommelier.structured;

import java.util.List;
import java.util.Set;

public record WineDetails(List<Wine> wines) {

	public record Wine(String title, String description) {
	}

	/** The model suggests, code decides: drop any wine the search never returned. */
	public WineDetails onlyKnown(Set<String> titles) {
		if (wines == null) {
			return new WineDetails(List.of());
		}
		return new WineDetails(wines.stream().filter(w -> w.title() != null && titles.contains(w.title())).toList());
	}
}
