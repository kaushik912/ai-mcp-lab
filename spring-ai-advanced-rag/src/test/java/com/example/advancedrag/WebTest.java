package com.example.advancedrag;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** Whole app, no network: models and store are stubs. */
@SpringBootTest(properties = { "spring.ai.model.chat=none", "spring.ai.model.embedding=none",
		"spring.datasource.url=jdbc:h2:mem:web-test" })
@AutoConfigureMockMvc
class WebTest {

	@Autowired
	MockMvc mvc;

	@MockitoBean
	ChatModel chatModel;

	@MockitoBean
	EmbeddingModel embeddingModel;

	@MockitoBean(name = "vectorStore")
	VectorStore vectorStore;

	@Test
	void chunksNeedNoModel() throws Exception {
		mvc.perform(get("/ingest/chunks").param("strategy", "section"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.count").value(170));
	}

	@Test
	void naiveRagAnswers() throws Exception {
		when(chatModel.getOptions()).thenReturn(ChatOptions.builder().build());
		when(chatModel.call(any(Prompt.class)))
				.thenReturn(new ChatResponse(List.of(new Generation(new AssistantMessage("ok")))));
		mvc.perform(post("/rag/naive").contentType(MediaType.APPLICATION_JSON).content("{\"message\":\"dental?\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.answer").value("ok"));
	}

	@Test
	void longQuestionRejected() throws Exception {
		mvc.perform(post("/rag/naive").contentType(MediaType.APPLICATION_JSON)
				.content("{\"message\":\"" + "x".repeat(1001) + "\"}")).andExpect(status().isBadRequest());
	}
}
