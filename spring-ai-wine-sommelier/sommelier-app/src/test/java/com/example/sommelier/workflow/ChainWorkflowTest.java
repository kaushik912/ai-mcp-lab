package com.example.sommelier.workflow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;

import com.example.sommelier.search.WineSearch;

import org.junit.jupiter.api.Test;

class ChainWorkflowTest {

	@Test
	void eachStepFeedsTheNext() {
		WineSearch search = mock(WineSearch.class);
		when(search.search(any(), any(), anyInt(), anyDouble()))
				.thenReturn(List.of(new WineSearch.Hit("W", "CELLAR", 1.0)));
		List<String> inputs = new ArrayList<>();
		var workflow = new ChainWorkflow(search, (system, user) -> {
			inputs.add(user);
			return "OUT" + inputs.size();
		});

		var steps = workflow.run("q");

		assertThat(inputs.get(0)).contains("CELLAR");
		assertThat(inputs.get(1)).contains("OUT1");
		assertThat(inputs.get(2)).contains("OUT2");
		assertThat(steps).extracting(ChainWorkflow.Step::grounded).containsExactly(true, false, false);
	}
}
