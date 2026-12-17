package com.example.sommelier.chat;

import com.example.sommelier.common.ChatRequest;
import com.example.sommelier.common.ConversationIds;
import jakarta.validation.Valid;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.client.advisor.SimpleLoggerAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/** Concept: the LLM is stateless; a memory advisor resends the last 5 messages. */
@RestController
class ChatController {

	record Reply(String answer, Integer promptTokens, Integer completionTokens) {
	}

	private final ChatClient chatClient;

	ChatController(ChatClient.Builder builder) {
		var memory = MessageWindowChatMemory.builder().maxMessages(5).build();
		this.chatClient = builder
				.defaultSystem("You are a friendly sommelier. Answer briefly.")
				.defaultAdvisors(MessageChatMemoryAdvisor.builder(memory).build(), new SimpleLoggerAdvisor())
				.build();
	}

	@PostMapping("/ai/chat")
	Reply chat(@RequestHeader(value = "X-User", required = false) String user, @Valid @RequestBody ChatRequest request) {
		String conversationId = ConversationIds.of(user, request.sessionId());
		ChatResponse response = chatClient.prompt()
				.user(request.message())
				.advisors(a -> a.param(ChatMemory.CONVERSATION_ID, conversationId))
				.call()
				.chatResponse();
		var usage = response.getMetadata().getUsage();
		return new Reply(response.getResult().getOutput().getText(), usage.getPromptTokens(),
				usage.getCompletionTokens());
	}
}
