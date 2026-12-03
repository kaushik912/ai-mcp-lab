package com.example.advancedrag.chat;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import reactor.core.publisher.Flux;

/** {@code X-User} is a pretend login for learning. Anyone can claim any name: not authentication. */
@RestController
class ChatController {

	private static final String USER = "[A-Za-z0-9_-]{1,30}";

	record Message(@NotBlank @Size(max = 1000) String message) {
	}

	private final ChatService chat;

	ChatController(ChatService chat) {
		this.chat = chat;
	}

	@PostMapping("/chat")
	ChatService.Reply ask(@RequestHeader("X-User") @Pattern(regexp = USER) String user,
			@Valid @RequestBody Message body) {
		return chat.ask(user, body.message());
	}

	@PostMapping(path = "/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
	Flux<String> stream(@RequestHeader("X-User") @Pattern(regexp = USER) String user,
			@Valid @RequestBody Message body) {
		return chat.stream(user, body.message());
	}

	/** What memory holds. No model call. */
	@GetMapping("/chat/history")
	List<ChatService.Turn> history(@RequestHeader("X-User") @Pattern(regexp = USER) String user) {
		return chat.history(user);
	}
}
