package com.example.sommelier.common;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/**
 * Fake login: X-User stands in for Spring Security's principal. The conversation id is built on the
 * server from the user, so a client can only pick among its OWN sessions.
 */
public final class ConversationIds {

	private ConversationIds() {
	}

	public static String of(String user, String sessionId) {
		if (user == null || !user.matches("[A-Za-z0-9-]{1,40}")) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Missing or invalid X-User header");
		}
		return user + ":" + (sessionId == null ? "default" : sessionId);
	}
}
