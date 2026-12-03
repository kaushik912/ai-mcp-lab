package com.example.sommelier.guardrail;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class RedactionTest {

	@Test
	void redactsContactDetailsButKeepsVintagesAndPrices() {
		assertThat(OutputRedactionAdvisor.redact("Mail a.b@x.co.in or call +91 98765 43210."))
				.isEqualTo("Mail [email] or call [phone].");
		assertThat(OutputRedactionAdvisor.redact("The 2018 vintage costs 1200.")).isEqualTo("The 2018 vintage costs 1200.");
	}
}
