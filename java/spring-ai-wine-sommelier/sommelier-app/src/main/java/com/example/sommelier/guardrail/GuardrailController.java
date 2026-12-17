package com.example.sommelier.guardrail;

import java.util.List;

import com.example.sommelier.common.ChatRequest;
import jakarta.validation.Valid;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.SafeGuardAdvisor;
import org.springframework.core.Ordered;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** Concept: guardrails as advisors. Word list on the way in, redaction on the way out. */
@RestController
class GuardrailController {

	static final String REFUSAL = "I can't help with that. Ask me about wine instead.";

	private final ChatClient chatClient;

	GuardrailController(ChatClient.Builder builder) {
		var inputGuard = SafeGuardAdvisor.builder()
				.sensitiveWords(List.of("password", "blackmail", "credit card"))
				.failureResponse(REFUSAL)
				.order(Ordered.HIGHEST_PRECEDENCE)
				.build();
		this.chatClient = builder
				.defaultSystem("You are a sommelier. Answer briefly.")
				.defaultAdvisors(inputGuard, new OutputRedactionAdvisor())
				.build();
	}

	@PostMapping("/ai/guardrail")
	String guarded(@Valid @RequestBody ChatRequest request) {
		return chatClient.prompt().user(request.message()).call().content();
	}
}
