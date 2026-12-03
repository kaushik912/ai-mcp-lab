package com.example.advancedrag.eval;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

class EvalSupportTest {

	@Test
	void ranksAndMetrics() {
		var ranks = EvalSupport.ranks(List.of("pays CR 1,800", "not there"), List.of("other", "It pays\nCR 1,800."));
		assertThat(ranks.ranks()).containsExactly(2, 0);
		assertThat(ranks.anyWithin(1)).isFalse();
		assertThat(ranks.anyWithin(3)).isTrue();
		assertThat(ranks.allWithin(3)).isFalse();
		assertThat(ranks.coverage(3)).isEqualTo(0.5);
		assertThat(ranks.reciprocalRank()).isEqualTo(0.5);
	}

	@Test
	void keywordMatchIsWholeWord() {
		assertThat(EvalSupport.mentions("Age **18**.", "18")).isTrue();
		assertThat(EvalSupport.mentions("Age 18.", "8")).isFalse();
		assertThat(EvalSupport.mentions("CR 7400 per day", "7,400")).isTrue();
		assertThat(EvalSupport.mentions("a 0.75 per cent benefit", "75")).isFalse();
		assertThat(EvalSupport.saysUnknown("I don’t know.")).isTrue();
	}

	@Test
	void questionSetLoads() {
		assertThat(EvalSupport.questions()).hasSize(40)
				.allSatisfy(q -> assertThat(q.evidence()).hasSameSizeAs(q.expected_sections()));
	}
}
