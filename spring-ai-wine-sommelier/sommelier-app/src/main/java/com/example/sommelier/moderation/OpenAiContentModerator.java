package com.example.sommelier.moderation;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

import org.springframework.ai.moderation.Categories;
import org.springframework.ai.moderation.ModerationModel;
import org.springframework.ai.moderation.ModerationPrompt;
import org.springframework.ai.moderation.ModerationResult;

class OpenAiContentModerator implements ContentModerator {

	private final ModerationModel model;

	OpenAiContentModerator(ModerationModel model) {
		this.model = model;
	}

	@Override
	public Verdict check(String text) {
		List<ModerationResult> results;
		try {
			results = model.call(new ModerationPrompt(text)).getResult().getOutput().getResults();
		}
		catch (RuntimeException e) {
			throw new Unavailable("OpenAI moderation call failed: " + e.getClass().getSimpleName());
		}
		if (results == null || results.isEmpty()) {
			throw new Unavailable("OpenAI moderation returned no result");
		}
		var names = new LinkedHashSet<String>();
		results.stream().filter(ModerationResult::isFlagged).forEach(r -> names.addAll(names(r.getCategories())));
		return new Verdict(results.stream().anyMatch(ModerationResult::isFlagged), List.copyOf(names));
	}

	/** May be empty for a flagged text: Spring AI does not map every OpenAI category. */
	private static List<String> names(Categories c) {
		List<String> names = new ArrayList<>();
		if (c.isHarassment() || c.isHarassmentThreatening()) {
			names.add("harassment");
		}
		if (c.isHate() || c.isHateThreatening()) {
			names.add("hate");
		}
		if (c.isSelfHarm() || c.isSelfHarmIntent() || c.isSelfHarmInstructions()) {
			names.add("self-harm");
		}
		if (c.isSexual() || c.isSexualMinors()) {
			names.add("sexual");
		}
		if (c.isViolence() || c.isViolenceGraphic()) {
			names.add("violence");
		}
		return names;
	}
}
