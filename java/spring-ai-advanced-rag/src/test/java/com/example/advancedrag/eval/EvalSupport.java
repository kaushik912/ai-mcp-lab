package com.example.advancedrag.eval;

import java.io.File;
import java.text.Normalizer;
import java.util.List;
import java.util.regex.Pattern;

import tools.jackson.databind.json.JsonMapper;

/** Question set and scoring rules. Plain code, unit tested without a key. */
final class EvalSupport {

	record Question(String id, boolean held_out, String trap, String question, List<String> expected_sections,
			List<String> distractor_sections, String answer, List<String> must_include, List<String> must_not_include,
			List<String> evidence) {
	}

	/** Where each piece of evidence first appeared, 1-based; 0 means not retrieved. */
	record Ranks(List<Integer> ranks) {

		boolean anyWithin(int k) {
			return ranks.stream().anyMatch(r -> r > 0 && r <= k);
		}

		boolean allWithin(int k) {
			return ranks.stream().allMatch(r -> r > 0 && r <= k);
		}

		double coverage(int k) {
			return ranks.stream().filter(r -> r > 0 && r <= k).count() / (double) ranks.size();
		}

		double reciprocalRank() {
			return ranks.stream().filter(r -> r > 0).mapToInt(r -> r).min().stream().mapToDouble(r -> 1.0 / r).sum();
		}
	}

	private EvalSupport() {
	}

	static List<Question> questions() {
		return List.of(JsonMapper.builder().build().readValue(new File("eval/questions.json"), Question[].class));
	}

	/** Letters and digits only, so line wrapping and table pipes do not matter. */
	static String key(String text) {
		return Normalizer.normalize(text, Normalizer.Form.NFKC).toLowerCase().replaceAll("[^a-z0-9]", "");
	}

	/** A section counts as found only if a chunk holds the quoted evidence, not merely part of the section. */
	static Ranks ranks(List<String> evidence, List<String> rankedChunks) {
		List<String> keys = rankedChunks.stream().map(EvalSupport::key).toList();
		return new Ranks(evidence.stream()
				.map(EvalSupport::key)
				.map(quote -> {
					for (int i = 0; i < keys.size(); i++) {
						if (keys.get(i).contains(quote)) {
							return i + 1;
						}
					}
					return 0;
				})
				.toList());
	}

	/** Whole-word match, ignoring case and thousands separators: "8" must not match "18". */
	static boolean mentions(String answer, String expected) {
		String haystack = plain(answer);
		String needle = plain(expected);
		return Pattern.compile("(?<![\\p{L}\\p{N}.])" + Pattern.quote(needle) + "(?![\\p{L}\\p{N}]|\\.\\d)")
				.matcher(haystack)
				.find();
	}

	static boolean saysUnknown(String answer) {
		String text = plain(answer);
		return text.contains("i don't know") || text.contains("i do not know");
	}

	private static String plain(String text) {
		return Normalizer.normalize(text, Normalizer.Form.NFKC)
				.toLowerCase()
				.replace('’', '\'')
				.replaceAll("[*_]", "")
				.replaceAll("(?<=\\d),(?=\\d{3})", "")
				.replaceAll("\\s+", " ");
	}
}
