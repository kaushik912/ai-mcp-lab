package com.example.sommelier;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;

import com.example.sommelier.structured.WineDetails;

import org.junit.jupiter.api.Test;

class UnitTest {

	@Test
	void inventedWinesAreDropped() {
		var details = new WineDetails(List.of(new WineDetails.Wine("Real", "a"), new WineDetails.Wine("Invented", "b")));
		assertThat(details.onlyKnown(Set.of("Real")).wines()).extracting(WineDetails.Wine::title).containsExactly("Real");
	}
}
