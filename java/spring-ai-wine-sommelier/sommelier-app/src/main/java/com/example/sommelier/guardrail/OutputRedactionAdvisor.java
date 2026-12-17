package com.example.sommelier.guardrail;

import java.util.List;
import java.util.regex.Pattern;

import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.CallAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.core.Ordered;

/** A custom advisor that guards the OUTPUT, which SafeGuardAdvisor does not do. */
public class OutputRedactionAdvisor implements CallAdvisor {

	private static final Pattern EMAIL = Pattern.compile("[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+");

	private static final Pattern PHONE = Pattern.compile("(?<!\\w)\\+?\\d(?:[ -]?\\d){9,13}(?!\\w)");

	static String redact(String text) {
		return PHONE.matcher(EMAIL.matcher(text).replaceAll("[email]")).replaceAll("[phone]");
	}

	@Override
	public ChatClientResponse adviseCall(ChatClientRequest request, CallAdvisorChain chain) {
		ChatClientResponse response = chain.nextCall(request);
		if (response.chatResponse() == null) {
			return response;
		}
		List<Generation> cleaned = response.chatResponse().getResults().stream()
				.map(g -> new Generation(new AssistantMessage(redact(String.valueOf(g.getOutput().getText()))),
						g.getMetadata()))
				.toList();
		return response.mutate()
				.chatResponse(new ChatResponse(cleaned, response.chatResponse().getMetadata()))
				.build();
	}

	@Override
	public String getName() {
		return "OutputRedactionAdvisor";
	}

	@Override
	public int getOrder() {
		return Ordered.HIGHEST_PRECEDENCE + 100;
	}
}
