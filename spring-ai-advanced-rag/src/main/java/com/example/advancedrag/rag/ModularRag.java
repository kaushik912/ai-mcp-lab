package com.example.advancedrag.rag;

import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicReference;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.ai.document.Document;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.rag.Query;
import org.springframework.ai.rag.advisor.RetrievalAugmentationAdvisor;
import org.springframework.ai.rag.generation.augmentation.ContextualQueryAugmenter;
import org.springframework.ai.rag.preretrieval.query.expansion.MultiQueryExpander;
import org.springframework.ai.rag.preretrieval.query.transformation.RewriteQueryTransformer;
import org.springframework.ai.rag.retrieval.join.ConcatenationDocumentJoiner;
import org.springframework.ai.rag.retrieval.search.DocumentRetriever;
import org.springframework.ai.rag.retrieval.search.VectorStoreDocumentRetriever;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.task.SimpleAsyncTaskExecutor;
import org.springframework.stereotype.Service;

/**
 * Experiments 3 and 4: RAG as a pipeline of replaceable stages.
 * rewrite -> expand -> retrieve -> join -> rerank/cut -> augment -> answer.
 */
@Service
public class ModularRag {

	public record Stages(boolean rewrite, boolean multiQuery, boolean rerank) {
	}

	public record QueryHits(String query, List<String> sections) {
	}

	/** {@code before} and {@code after}: the candidates' order around the reranking step. */
	public record Trace(String rewritten, List<QueryHits> queries, List<String> before, List<String> after,
			boolean rerankFellBack) {
	}

	public record Cost(int modelCalls, long tokens, long millis) {
	}

	/** {@code searched}: candidates in search order; {@code ranked}: the same after any reranking. */
	public record Result(String answer, Trace trace, List<Document> searched, List<Document> ranked,
			List<Document> used, Cost cost) {
	}

	public static final PromptTemplate ANSWER = new PromptTemplate("""
			{query}

			Context:
			---------------------
			{context}
			---------------------
			Answer using only the context. If the context does not contain the answer, reply "I don't know".
			""");

	public static final PromptTemplate NO_CONTEXT =new PromptTemplate("Reply exactly: I don't know");

	private final ChatModel chatModel;

	private final VectorStore vectorStore;

	private final int topK;

	private final int candidates;

	private final String rerankModel;

	private final SimpleAsyncTaskExecutor executor = new SimpleAsyncTaskExecutor("rag-");

	ModularRag(ChatModel chatModel, VectorStore vectorStore, @Value("${rag.top-k}") int topK,
			@Value("${rag.candidates}") int candidates, @Value("${rag.rerank-model}") String rerankModel) {
		this.chatModel = chatModel;
		this.vectorStore = vectorStore;
		this.topK = topK;
		this.candidates = candidates;
		this.rerankModel = rerankModel;
		this.executor.setVirtualThreads(true);
	}

	public Result ask(String question, Stages stages) {
		return ask(question, stages, vectorStore);
	}

	public Result ask(String question, Stages stages, VectorStore store) {
		long start = System.nanoTime();
		var usage = new UsageAdvisor();
		var rewritten = new AtomicReference<String>();
		Queue<QueryHits> queries = new ConcurrentLinkedQueue<>();
		var before = new AtomicReference<List<Document>>(List.of());
		var ranked = new AtomicReference<List<Document>>(List.of());
		var reranker = new LlmReranker(ChatClient.builder(chatModel)
				.defaultOptions(OpenAiChatOptions.builder().model(rerankModel).temperature(0.0))
				.defaultAdvisors(usage)
				.build());

		DocumentRetriever search = VectorStoreDocumentRetriever.builder().vectorStore(store).topK(candidates).build();
		var pipeline = RetrievalAugmentationAdvisor.builder()
				.documentRetriever(query -> {
					List<Document> found = search.retrieve(query);
					queries.add(new QueryHits(query.text(), sections(found)));
					return found;
				})
				.documentJoiner(new ConcatenationDocumentJoiner())
				.documentPostProcessors((Query original, List<Document> joined) -> {
					List<Document> pool = joined.stream().limit(candidates).toList();
					before.set(pool);
					ranked.set(stages.rerank() ? reranker.process(original, pool) : pool);
					return ranked.get().stream().limit(topK).toList();
				})
				.queryAugmenter(ContextualQueryAugmenter.builder()
						.promptTemplate(ANSWER)
						.emptyContextPromptTemplate(NO_CONTEXT)
						.build())
				.taskExecutor(executor);

		// Query transformers get a clean client: no system prompt, memory or guard of the answering client.
		if (stages.rewrite()) {
			var rewrite = RewriteQueryTransformer.builder()
					.chatClientBuilder(ChatClient.builder(chatModel).defaultAdvisors(usage))
					.targetSearchSystem("employee benefits handbook")
					.build();
			pipeline.queryTransformers(query -> {
				Query result = rewrite.transform(query);
				rewritten.set(result.text());
				return result;
			});
		}
		if (stages.multiQuery()) {
			pipeline.queryExpander(MultiQueryExpander.builder()
					.chatClientBuilder(ChatClient.builder(chatModel).defaultAdvisors(usage))
					.numberOfQueries(3)
					.includeOriginal(true)
					.build());
		}

		ChatClientResponse response = ChatClient.builder(chatModel)
				.defaultSystem(NaiveRag.SYSTEM)
				.defaultAdvisors(pipeline.build(), usage)
				.build()
				.prompt()
				.user(question)
				.call()
				.chatClientResponse();

		List<Document> used = ranked.get().stream().limit(topK).toList();
		var trace = new Trace(rewritten.get(), List.copyOf(queries), sections(before.get()), sections(ranked.get()),
				reranker.fellBack());
		var cost = new Cost(usage.calls(), usage.tokens(), (System.nanoTime() - start) / 1_000_000);
		return new Result(response.chatResponse().getResult().getOutput().getText(), trace, before.get(), ranked.get(),
				used, cost);
	}

	public static List<String> sections(List<Document> documents) {
		return documents.stream().map(d -> String.valueOf(d.getMetadata().get("sections"))).toList();
	}
}
