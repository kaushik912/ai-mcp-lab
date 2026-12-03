package com.example.sommelier.moderation;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.openai.OpenAiModerationModel;
import org.springframework.ai.openai.OpenAiModerationOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class ModerationConfig {

	/** Built by hand with its OWN key and URL, so the OpenRouter key never goes to OpenAI or back. */
	@Bean
	@ConditionalOnProperty(name = "app.moderation.provider", havingValue = "openai", matchIfMissing = true)
	ContentModerator openAiModerator(@Value("${app.moderation.openai-api-key:}") String apiKey,
			@Value("${app.moderation.openai-base-url}") String baseUrl) {
		if (apiKey.isBlank()) {
			return text -> {
				throw new ContentModerator.Unavailable("OPENAI_API_KEY is not set");
			};
		}
		var options = OpenAiModerationOptions.builder().model("omni-moderation-latest");
		options.apiKey(apiKey);
		options.baseUrl(baseUrl);
		return new OpenAiContentModerator(OpenAiModerationModel.builder().options(options.build()).build());
	}

	@Bean
	@ConditionalOnProperty(name = "app.moderation.provider", havingValue = "llm")
	ContentModerator llmModerator(ChatClient.Builder builder, @Value("${app.moderation.llm-model}") String model) {
		return new LlmContentModerator(
				builder.defaultOptions(OpenAiChatOptions.builder().model(model).temperature(0.0)).build());
	}
}
