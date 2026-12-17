package com.example.sommelier.moderation;

import java.util.List;

public interface ContentModerator {

	record Verdict(boolean flagged, List<String> categories) {
	}

	/** Throws {@link Unavailable} when no verdict can be obtained. Never guesses "safe". */
	Verdict check(String text);

	class Unavailable extends RuntimeException {
		public Unavailable(String message) {
			super(message);
		}
	}
}
