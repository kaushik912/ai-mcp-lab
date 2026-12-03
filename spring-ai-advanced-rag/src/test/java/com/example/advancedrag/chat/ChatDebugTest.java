package com.example.advancedrag.chat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import com.example.advancedrag.rag.RetrievedChunk;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** Default settings: the model answers freely and the reply carries every candidate chunk. No network. */
@SpringBootTest(properties = { "spring.ai.model.chat=none", "spring.ai.model.embedding=none",
		"spring.datasource.url=jdbc:h2:mem:chat-debug-test" })
class ChatDebugTest {

	@Autowired
	ChatService chat;

	@MockitoBean
	ChatModel model;

	@MockitoBean
	EmbeddingModel embeddingModel;

	@MockitoBean(name = "vectorStore")
	VectorStore store;

	@Test
	void showsAllCandidatesAndMarksThoseSent() {
		when(model.getOptions()).thenReturn(OpenAiChatOptions.builder().build());
		when(store.similaritySearch(any(SearchRequest.class))).thenReturn(IntStream.rangeClosed(1, 8)
				.mapToObj(i -> Document.builder()
						.text("passage " + i)
						.metadata(Map.<String, Object>of("sections", "S" + i))
						.score(1.0 - i / 10.0)
						.build())
				.toList());
		when(model.call(any(Prompt.class)))
				.thenReturn(new ChatResponse(List.of(new Generation(new AssistantMessage("plain answer")))));

		var reply = chat.ask("zed", "room limit?");

		assertThat(reply.answer()).isEqualTo("plain answer");
		assertThat(reply.retrieved()).hasSize(8);
		assertThat(reply.retrieved()).filteredOn(RetrievedChunk::sent)
				.extracting(RetrievedChunk::sections)
				.containsExactly("S1", "S2", "S3");
		var prompt = ArgumentCaptor.forClass(Prompt.class);
		org.mockito.Mockito.verify(model).call(prompt.capture());
		assertThat(prompt.getValue().getContents()).contains("passage 3").doesNotContain("passage 4");
		assertThat(chat.history("zed")).extracting(ChatService.Turn::text).containsExactly("room limit?", "plain answer");
	}
}
