package com.example.advancedrag.rag;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.CallAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.core.Ordered;

/** Counts chat calls and tokens across every stage of one request. Counts only, never text. */
class UsageAdvisor implements CallAdvisor {

	private final AtomicInteger calls = new AtomicInteger();

	private final AtomicLong tokens = new AtomicLong();

	@Override
	public ChatClientResponse adviseCall(ChatClientRequest request, CallAdvisorChain chain) {
		ChatClientResponse response = chain.nextCall(request);
		calls.incrementAndGet();
		var chat = response.chatResponse();
		if (chat != null && chat.getMetadata().getUsage() != null) {
			Integer total = chat.getMetadata().getUsage().getTotalTokens();
			tokens.addAndGet(total == null ? 0 : total);
		}
		return response;
	}

	int calls() {
		return calls.get();
	}

	long tokens() {
		return tokens.get();
	}

	@Override
	public String getName() {
		return "usage";
	}

	/** Last before the model, so it sees exactly one call per request to the model. */
	@Override
	public int getOrder() {
		return Ordered.LOWEST_PRECEDENCE - 1;
	}
}
