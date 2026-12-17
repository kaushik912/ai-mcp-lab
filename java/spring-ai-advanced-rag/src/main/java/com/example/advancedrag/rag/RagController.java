package com.example.advancedrag.rag;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import com.fasterxml.jackson.annotation.JsonInclude;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class RagController {

	record Question(@NotBlank @Size(max = 1000) String message) {
	}

	/** {@code retrieved} is left out unless {@code rag.debug-retrieval} is on. */
	@JsonInclude(JsonInclude.Include.NON_NULL)
	record Reply(String answer, List<String> used, ModularRag.Trace trace, ModularRag.Cost cost,
			List<RetrievedChunk> retrieved) {
	}

	private final NaiveRag naive;

	private final ModularRag modular;

	private final ModularRag.Stages modularStages;

	private final boolean debugRetrieval;

	RagController(NaiveRag naive, ModularRag modular, @Value("${rag.modular.rewrite}") boolean rewrite,
			@Value("${rag.modular.multi-query}") boolean multiQuery,
			@Value("${rag.debug-retrieval}") boolean debugRetrieval) {
		this.debugRetrieval = debugRetrieval;
		this.naive = naive;
		this.modular = modular;
		this.modularStages = new ModularRag.Stages(rewrite, multiQuery, false);
	}

	@PostMapping("/rag/naive")
	NaiveRag.Reply naive(@Valid @RequestBody Question question) {
		return naive.ask(question.message());
	}

	@PostMapping("/rag/modular")
	Reply modular(@Valid @RequestBody Question question) {
		return reply(modular.ask(question.message(), modularStages));
	}

	@PostMapping("/rag/rerank")
	Reply rerank(@Valid @RequestBody Question question) {
		return reply(modular.ask(question.message(), new ModularRag.Stages(false, false, true)));
	}

	private Reply reply(ModularRag.Result result) {
		var retrieved = debugRetrieval ? RetrievedChunk.of(result.searched(), result.ranked(), result.used().size())
				: null;
		return new Reply(result.answer(), ModularRag.sections(result.used()), result.trace(), result.cost(), retrieved);
	}
}
