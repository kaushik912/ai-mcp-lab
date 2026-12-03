package com.example.advancedrag.chat;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import com.example.advancedrag.rag.ModularRag;
import com.example.advancedrag.rag.NaiveRag;
import com.example.advancedrag.rag.RetrievedChunk;
import com.fasterxml.jackson.annotation.JsonInclude;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.client.advisor.SafeGuardAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.ChatMemoryRepository;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.document.Document;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.rag.Query;
import org.springframework.ai.rag.advisor.RetrievalAugmentationAdvisor;
import org.springframework.ai.rag.generation.augmentation.ContextualQueryAugmenter;
import org.springframework.ai.rag.preretrieval.query.transformation.CompressionQueryTransformer;
import org.springframework.ai.rag.preretrieval.query.transformation.QueryTransformer;
import org.springframework.ai.rag.retrieval.search.DocumentRetriever;
import org.springframework.ai.rag.retrieval.search.VectorStoreDocumentRetriever;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Service;

import reactor.core.publisher.Flux;

/**
 * Experiments 5 to 7: RAG that remembers. Order: guard, memory adds history, retrieval searches and adds context,
 * model. A blocked message is never saved, and memory saves the question as typed, not the version stuffed with
 * context.
 */
@Service
class ChatService {

	record Turn(String role, String text) {
	}

	/** {@code searchQuery} and {@code retrieved} appear with {@code rag.debug-retrieval}. */
	@JsonInclude(JsonInclude.Include.NON_NULL)
	record Reply(String answer, String searchQuery, List<RetrievedChunk> retrieved) {
	}

	/** What one request's retrieval saw. Travels in the advisor context, so requests do not share it. */
	private record Seen(String searchQuery, List<Document> candidates) {
	}

	private static final String SEEN = "retrieval-seen";

	static final String BLOCKED = "Sorry, I can't help with that request.";

	/** Lower runs first. Memory defaults to HIGHEST_PRECEDENCE + 200; SafeGuardAdvisor's own default, 0, is after it. */
	static final int GUARD_ORDER = Ordered.HIGHEST_PRECEDENCE + 100;

	private final ChatClient chatClient;

	private final ChatMemory memory;

	private final int topK;

	private final boolean debugRetrieval;

	ChatService(ChatModel chatModel, VectorStore vectorStore, ChatMemoryRepository repository,
			@Value("${rag.top-k}") int topK, @Value("${rag.candidates}") int candidates,
			@Value("${rag.debug-retrieval}") boolean debugRetrieval, @Value("${chat.window}") int window,
			@Value("${chat.guard.blocked-phrases}") List<String> blockedPhrases) {
		this.topK = topK;
		this.debugRetrieval = debugRetrieval;
		// Plain substring match, ignoring case: a cheap first layer, easy to get around by rephrasing.
		var guard = SafeGuardAdvisor.builder()
				.sensitiveWords(blockedPhrases)
				.failureResponse(BLOCKED)
				.order(GUARD_ORDER)
				.build();
		this.memory = MessageWindowChatMemory.builder().chatMemoryRepository(repository).maxMessages(window).build();

		// "And for my spouse?" finds nothing useful by itself: turn it into a standalone search query first.
		var compress = CompressionQueryTransformer.builder().chatClientBuilder(ChatClient.builder(chatModel)).build();
		QueryTransformer compressFollowUps = query -> query.history()
				.stream()
				.anyMatch(m -> m.getMessageType() == MessageType.ASSISTANT) ? compress.transform(query) : query;

		// Fetch more than the model gets, so the debug view can show what just missed the cut.
		DocumentRetriever search = VectorStoreDocumentRetriever.builder()
				.vectorStore(vectorStore)
				.topK(candidates)
				.build();

		var retrieval = RetrievalAugmentationAdvisor.builder()
				.queryTransformers(compressFollowUps)
				.documentRetriever(query -> {
					List<Document> found = search.retrieve(query);
					seen(query).set(new Seen(query.text(), found));
					return found;
				})
				.documentPostProcessors((Query query, List<Document> found) -> found.stream().limit(topK).toList())
				.queryAugmenter(ContextualQueryAugmenter.builder()
						.promptTemplate(ModularRag.ANSWER)
						.emptyContextPromptTemplate(ModularRag.NO_CONTEXT)
						.build())
				.build();

		this.chatClient = ChatClient.builder(chatModel)
				.defaultSystem(NaiveRag.SYSTEM)
				// Without this a streamed reply carries no token usage.
				.defaultOptions(OpenAiChatOptions.builder().streamUsage(true))
				.defaultAdvisors(guard, MessageChatMemoryAdvisor.builder(memory).build(), retrieval, new TokenLogAdvisor())
				.build();
	}

	@SuppressWarnings("unchecked")
	private static AtomicReference<Seen> seen(Query query) {
		return (AtomicReference<Seen>) query.context().get(SEEN);
	}

	Reply ask(String user, String message) {
		var seen = new AtomicReference<Seen>();
		ChatClientResponse response = prompt(user, message, seen).call().chatClientResponse();
		String answer = response.chatResponse().getResult().getOutput().getText();
		if (!debugRetrieval) {
			return new Reply(answer, null, null);
		}
		// Nothing seen when the guard refused: retrieval never ran.
		Seen found = seen.get();
		return found == null ? new Reply(answer, null, List.of())
				: new Reply(answer, found.searchQuery(), RetrievedChunk.of(found.candidates(), found.candidates(), topK));
	}

	Flux<String> stream(String user, String message) {
		return prompt(user, message, new AtomicReference<>()).stream().content();
	}

	List<Turn> history(String user) {
		return memory.get(conversationId(user))
				.stream()
				.map(m -> new Turn(m.getMessageType().getValue(), m.getText()))
				.toList();
	}

	private ChatClient.ChatClientRequestSpec prompt(String user, String message, AtomicReference<Seen> seen) {
		return chatClient.prompt()
				.user(message)
				.advisors(a -> a.param(ChatMemory.CONVERSATION_ID, conversationId(user)).param(SEEN, seen));
	}

	/** Built here, never taken whole from the client. The column holds 36 characters. */
	private static String conversationId(String user) {
		return "user-" + user;
	}
}
