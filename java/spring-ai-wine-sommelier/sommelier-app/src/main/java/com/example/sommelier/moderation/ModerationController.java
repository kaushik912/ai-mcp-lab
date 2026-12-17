package com.example.sommelier.moderation;

import java.util.List;
import java.util.Map;

import com.example.sommelier.common.ChatRequest;
import jakarta.validation.Valid;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** Concept: moderate input AND output, and fail closed. */
@RestController
class ModerationController {

	private static final Logger log = LoggerFactory.getLogger(ModerationController.class);

	private final ChatClient chatClient;

	private final ContentModerator moderator;

	ModerationController(ChatClient.Builder builder, ContentModerator moderator) {
		this.chatClient = builder.defaultSystem("You are a sommelier. Answer briefly.").build();
		this.moderator = moderator;
	}

	@PostMapping("/ai/moderation")
	ResponseEntity<Map<String, Object>> moderated(@Valid @RequestBody ChatRequest request) {
		var input = moderator.check(request.message());
		if (input.flagged()) {
			return blocked("input", input.categories());
		}
		String answer = chatClient.prompt().user(request.message()).call().content();
		var output = moderator.check(answer);
		if (output.flagged()) {
			return blocked("output", output.categories());
		}
		return ResponseEntity.ok(Map.of("answer", answer));
	}

	private static ResponseEntity<Map<String, Object>> blocked(String stage, List<String> categories) {
		return ResponseEntity.status(HttpStatus.FORBIDDEN)
				.body(Map.of("error", "Content violates safety policy", "stage", stage, "categories",
						categories == null ? List.of() : categories));
	}

	@ExceptionHandler(ContentModerator.Unavailable.class)
	ResponseEntity<Map<String, Object>> unavailable(ContentModerator.Unavailable e) {
		log.warn("Moderation unavailable, request rejected: {}", e.getMessage());
		return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
				.body(Map.of("error", "Moderation unavailable, request rejected"));
	}
}
