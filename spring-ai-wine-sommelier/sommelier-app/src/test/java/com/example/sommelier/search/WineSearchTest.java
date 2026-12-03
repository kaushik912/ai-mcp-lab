package com.example.sommelier.search;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.Filter;

class WineSearchTest {

	@Test
	void hostileRegionStaysAPlainValue() {
		VectorStore store = mock(VectorStore.class);
		when(store.similaritySearch(any(SearchRequest.class))).thenReturn(List.of());
		String hostile = "x' || region != 'x";

		new WineSearch(store).search("q", hostile, 99, 0);

		var request = ArgumentCaptor.forClass(SearchRequest.class);
		verify(store).similaritySearch(request.capture());
		var filter = request.getValue().getFilterExpression();
		assertThat(filter.type()).isEqualTo(Filter.ExpressionType.EQ);
		assertThat(((Filter.Value) filter.right()).value()).isEqualTo(hostile);
		assertThat(request.getValue().getTopK()).isEqualTo(10);
	}
}
