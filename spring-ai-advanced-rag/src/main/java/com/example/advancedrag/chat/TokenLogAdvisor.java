package com.example.advancedrag.chat;

import java.util.concurrent.atomic.AtomicLong;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClientMessageAggregator;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.CallAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisor;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisorChain;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.core.Ordered;

import reactor.core.publisher.Flux;

/**
 * Experiment 6: one advisor for both styles. {@code .call()} sees one response; {@code .stream()} sees many pieces,
 * so they are aggregated and logged once at the end. Logs numbers only, never prompt or reply text.
 */
class TokenLogAdvisor implements CallAdvisor, StreamAdvisor {

	private static final Logger log = LoggerFactory.getLogger(TokenLogAdvisor.class);

	@Override
	public ChatClientResponse adviseCall(ChatClientRequest request, CallAdvisorChain chain) {
		long start = System.nanoTime();
		ChatClientResponse response = chain.nextCall(request);
		write("call", response, millisSince(start), millisSince(start));
		return response;
	}

	@Override
	public Flux<ChatClientResponse> adviseStream(ChatClientRequest request, StreamAdvisorChain chain) {
		return Flux.defer(() -> {
			long start = System.nanoTime();
			var first = new AtomicLong(-1);
			Flux<ChatClientResponse> pieces = chain.nextStream(request)
					.doOnNext(r -> first.compareAndSet(-1, millisSince(start)));
			// The pieces pass through unchanged; the callback gets the whole reply.
			return new ChatClientMessageAggregator().aggregateChatClientResponse(pieces,
					whole -> write("stream", whole, first.get(), millisSince(start)));
		});
	}

	private static void write(String mode, ChatClientResponse response, long firstMillis, long totalMillis) {
		var chat = response.chatResponse();
		Usage usage = chat == null ? null : chat.getMetadata().getUsage();
		log.info("{} tokens in={} out={} firstTokenMs={} totalMs={}", mode,
				usage == null ? null : usage.getPromptTokens(), usage == null ? null : usage.getCompletionTokens(),
				firstMillis, totalMillis);
	}

	private static long millisSince(long start) {
		return (System.nanoTime() - start) / 1_000_000;
	}

	@Override
	public String getName() {
		return "token-log";
	}

	/** Closest to the model, after memory and retrieval have built the prompt. */
	@Override
	public int getOrder() {
		return Ordered.LOWEST_PRECEDENCE - 1;
	}
}
