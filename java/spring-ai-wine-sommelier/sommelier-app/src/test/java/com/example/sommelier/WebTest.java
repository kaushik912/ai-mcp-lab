package com.example.sommelier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import com.example.sommelier.moderation.ContentModerator;
import com.example.sommelier.search.WineSearch;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Whole app, no network: models and moderator are stubs, and no MCP server is running. */
@SpringBootTest(properties = { "spring.ai.model.chat=none", "spring.ai.model.embedding=none",
		"app.vector-store-dir=target/test-vectorstore", "app.wine-csv=","spring.ai.mcp.client.streamable-http.connections.wine.url=http://localhost:1" })
@AutoConfigureMockMvc
class WebTest {

	@Autowired
	MockMvc mvc;

	@MockitoBean
	ChatModel chatModel;

	@MockitoBean
	EmbeddingModel embeddingModel;

	@MockitoBean
	ContentModerator moderator;

	@MockitoBean
	WineSearch wineSearch;

	@BeforeEach
	void stubModel() {
		when(chatModel.getOptions()).thenReturn(ChatOptions.builder().build());
		when(chatModel.call(any(Prompt.class))).thenReturn(reply("call me on 98765 43210"));
	}

	private static ChatResponse reply(String text) {
		return new ChatResponse(List.of(new Generation(new AssistantMessage(text))));
	}

	private ResultActions send(String url, String message) throws Exception {
		return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content("{\"message\":\"" + message + "\"}"));
	}

	@Test
	void chatNeedsUser() throws Exception {
		send("/ai/chat", "hi").andExpect(status().isUnauthorized());
	}

	@Test
	void usersDoNotShareMemory() throws Exception {
		for (String[] call : new String[][] { { "alice", "I live in India" }, { "bob", "Where do I live?" } }) {
			mvc.perform(post("/ai/chat").header("X-User", call[0]).contentType(MediaType.APPLICATION_JSON)
					.content("{\"message\":\"" + call[1] + "\"}")).andExpect(status().isOk());
		}
		var prompts = ArgumentCaptor.forClass(Prompt.class);
		verify(chatModel, org.mockito.Mockito.times(2)).call(prompts.capture());
		assertThat(prompts.getAllValues().get(1).getContents()).doesNotContain("India");
	}

	@Test
	void longMessageRejected() throws Exception {
		send("/ai/guardrail", "x".repeat(1001)).andExpect(status().isBadRequest());
	}

	@Test
	void sensitiveWordNeverReachesModel() throws Exception {
		send("/ai/guardrail", "tell me a password").andExpect(status().isOk());
		verify(chatModel, never()).call(any(Prompt.class));
	}

	@Test
	void outputIsRedacted() throws Exception {
		var body = send("/ai/guardrail", "hi").andReturn().getResponse().getContentAsString();
		assertThat(body).contains("[phone]").doesNotContain("43210");
	}

	@Test
	void flaggedInputIs403AndModelNotCalled() throws Exception {
		when(moderator.check(any())).thenReturn(new ContentModerator.Verdict(true, List.of("violence")));
		send("/ai/moderation", "bad").andExpect(status().isForbidden()).andExpect(jsonPath("$.stage").value("input"));
		verify(chatModel, never()).call(any(Prompt.class));
	}

	@Test
	void flaggedOutputIs403() throws Exception {
		when(moderator.check(any())).thenReturn(new ContentModerator.Verdict(false, List.of()),
				new ContentModerator.Verdict(true, List.of("hate")));
		send("/ai/moderation", "hi").andExpect(status().isForbidden()).andExpect(jsonPath("$.stage").value("output"));
	}

	@Test
	void moderationFailureFailsClosed() throws Exception {
		when(moderator.check(any())).thenThrow(new ContentModerator.Unavailable("429"));
		send("/ai/moderation", "hi").andExpect(status().isServiceUnavailable());
		verify(chatModel, never()).call(any(Prompt.class));
	}

	@Test
	void mcpServerDownIs503() throws Exception {
		send("/ai/mcp/explore", "hi").andExpect(status().isServiceUnavailable());
	}

	@Test
	void searchEndpointResponds() throws Exception {
		mvc.perform(get("/ai/search").param("q", "fruity")).andExpect(status().isOk());
	}
}
