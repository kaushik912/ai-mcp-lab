package com.example.sommelier.workflow;

import java.util.List;

import com.example.sommelier.common.ChatRequest;
import com.example.sommelier.search.WineSearch;
import jakarta.validation.Valid;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class ChainController {

	private final ChainWorkflow workflow;

	ChainController(ChatClient.Builder builder, WineSearch wineSearch) {
		ChatClient chatClient = builder.build();   // no memory: each step sees only what we pass in
		this.workflow = new ChainWorkflow(wineSearch,
				(system, user) -> chatClient.prompt().system(system).user(user).call().content());
	}

	@PostMapping("/ai/chain")
	List<ChainWorkflow.Step> chain(@Valid @RequestBody ChatRequest request) {
		return workflow.run(request.message());
	}
}
