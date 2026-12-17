package com.example.wineserver;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.core.io.ClassPathResource;

class WineSearchToolsTest {

	private final VectorStore store = mock(VectorStore.class);

	@Test
	void capsTopK() {
		when(store.similaritySearch(any(SearchRequest.class))).thenReturn(List.of());
		new WineSearchTools(store).search("fruity", 500);
		var request = ArgumentCaptor.forClass(SearchRequest.class);
		verify(store).similaritySearch(request.capture());
		assertThat(request.getValue().getTopK()).isEqualTo(WineSearchTools.MAX_TOP_K);
	}

	@Test
	void blankQueryNeverSearches() {
		assertThat(new WineSearchTools(store).search(" ", 3)).isEmpty();
	}

	@Test
	void dataLoadsWithTitleInTextAndMetadata() throws IOException {
		var docs = WineData.documents(WineData.fromJson(new ClassPathResource("wines.json").getInputStream().readAllBytes()));
		assertThat(docs).hasSizeGreaterThanOrEqualTo(40).allSatisfy(d -> assertThat(d.getText())
				.contains((String) d.getMetadata().get("title")));
	}

	@Test
	void csvRowsGetCleanTitleAndRegionFromParentheses() {
		String csv = """
				,description,title
				0,"Crisp, with ""green"" apple.",Nicosia 2013 Bianco  (Etna)
				1,Plain.,No Region 2010 Red
				2,Bold.,Nefarious 2010 Red (Columbia Valley (WA))
				""";
		var wines = WineData.fromCsv(csv.getBytes(StandardCharsets.UTF_8));
		assertThat(wines).extracting(WineData.Wine::title)
				.containsExactly("Nicosia 2013 Bianco (Etna)", "No Region 2010 Red", "Nefarious 2010 Red (Columbia Valley (WA))");
		assertThat(wines).extracting(WineData.Wine::region).containsExactly("Etna", null, "Columbia Valley (WA)");
		assertThat(wines.get(0).description()).isEqualTo("Crisp, with \"green\" apple.");
		assertThat(WineData.documents(wines).get(1).getMetadata()).containsOnlyKeys("title");
	}

	@Test
	void embedsInBatchesNotOnePerWine() {
		var model = mock(EmbeddingModel.class);
		when(model.embed(anyList())).thenAnswer(call -> Collections.nCopies(call.<List<?>>getArgument(0).size(), new float[] { 1 }));
		var documents = IntStream.range(0, BatchedEmbeddingModel.BATCH + 1).mapToObj(i -> new Document("wine " + i)).toList();
		var batched = new BatchedEmbeddingModel(model);
		batched.prefetch(documents);
		SimpleVectorStore.builder(batched).build().add(documents);
		verify(model, times(2)).embed(anyList());
		verify(model, never()).embed(any(Document.class));
	}
}
