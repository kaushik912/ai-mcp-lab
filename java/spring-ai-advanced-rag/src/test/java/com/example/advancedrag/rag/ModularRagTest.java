package com.example.advancedrag.rag;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.document.Document;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;

/** Pipeline wiring with a stub model and store. No network. */
class ModularRagTest {

	private final ChatModel model = mock(ChatModel.class);

	private final VectorStore store = mock(VectorStore.class);

	private ModularRag rag;

	@BeforeEach
	void setUp() {
		when(model.getOptions()).thenReturn(OpenAiChatOptions.builder().build());
		var documents = IntStream.rangeClosed(1, 8)
				.mapToObj(i -> Document.builder()
						.text("passage " + i)
						.metadata(Map.<String, Object>of("sections", "S" + i))
						.score(1.0 - i / 10.0)
						.build())
				.toList();
		when(store.similaritySearch(any(SearchRequest.class))).thenReturn(documents);
		rag = new ModularRag(model, store, 3, 8, "rerank-model");
	}

	private static ChatResponse reply(String text) {
		return new ChatResponse(List.of(new Generation(new AssistantMessage(text))));
	}

	@Test
	void noStagesMeansOneCallAndTopThree() {
		when(model.call(any(Prompt.class))).thenReturn(reply("answer"));
		var result = rag.ask("q", new ModularRag.Stages(false, false, false));
		assertThat(result.cost().modelCalls()).isEqualTo(1);
		assertThat(ModularRag.sections(result.used())).containsExactly("S1", "S2", "S3");
		var prompt = ArgumentCaptor.forClass(Prompt.class);
		verify(model).call(prompt.capture());
		assertThat(prompt.getValue().getContents()).contains("passage 3").doesNotContain("passage 4");
	}

	@Test
	void rerankerChangesWhatTheModelSees() {
		when(model.call(any(Prompt.class))).thenReturn(reply("{\"order\":[8,7]}"), reply("answer"));
		var result = rag.ask("q", new ModularRag.Stages(false, false, true));
		assertThat(ModularRag.sections(result.used())).containsExactly("S8", "S7", "S1");
		assertThat(result.trace().before()).startsWith("S1", "S2");
		assertThat(RetrievedChunk.of(result.searched(), result.ranked(), 3).getFirst()).satisfies(chunk -> {
			assertThat(chunk.sections()).isEqualTo("S8");
			assertThat(chunk.searchRank()).isEqualTo(8);
			assertThat(chunk.sent()).isTrue();
		});
		assertThat(result.trace().rerankFellBack()).isFalse();
		assertThat(result.cost().modelCalls()).isEqualTo(2);
	}

	@Test
	void unknownPassageNumberKeepsRetrievalOrder() {
		when(model.call(any(Prompt.class))).thenReturn(reply("{\"order\":[9,1]}"), reply("answer"));
		var result = rag.ask("q", new ModularRag.Stages(false, false, true));
		assertThat(ModularRag.sections(result.used())).containsExactly("S1", "S2", "S3");
		assertThat(result.trace().rerankFellBack()).isTrue();
	}

	@Test
	void garbageReplyKeepsRetrievalOrder() {
		when(model.call(any(Prompt.class))).thenReturn(reply("the best one is the second"), reply("answer"));
		assertThat(rag.ask("q", new ModularRag.Stages(false, false, true)).trace().rerankFellBack()).isTrue();
	}

	@Test
	void rewriteAndMultiQuerySearchEveryVariant() {
		when(model.call(any(Prompt.class))).thenReturn(reply("rewritten"), reply("one\ntwo\nthree"), reply("answer"));
		var result = rag.ask("q", new ModularRag.Stages(true, true, false));
		assertThat(result.trace().rewritten()).isEqualTo("rewritten");
		assertThat(result.trace().queries()).extracting(ModularRag.QueryHits::query)
				.containsExactlyInAnyOrder("rewritten", "one", "two", "three");
		assertThat(result.trace().before()).hasSize(8);
		verify(model, times(3)).call(any(Prompt.class));
	}
}
