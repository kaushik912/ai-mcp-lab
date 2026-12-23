package com.example.agent;

import com.google.adk.agents.BaseAgent;
import com.google.adk.agents.LlmAgent;
import com.google.adk.models.langchain4j.LangChain4j;
import dev.langchain4j.model.openai.OpenAiChatModel;

/** A host agent with two local sub-agents. No servers, cards or HTTP between them. */
public class Agents {

    public static final BaseAgent ROOT_AGENT = initAgent();

    private static BaseAgent initAgent() {
        String modelName = "deepseek/deepseek-v4.1-flash";
        LangChain4j model = LangChain4j.builder()
            .modelName(modelName)
            .chatModel(OpenAiChatModel.builder()
                .baseUrl("https://openrouter.ai/api/v1")
                .apiKey(System.getenv("OPENROUTER_API_KEY"))
                .modelName(modelName)
                .build())
            .build();

        LlmAgent joke = LlmAgent.builder()
            .name("joke_agent")
            .model(model)
            .description("Tells jokes.")
            .instruction("Reply with exactly one short, original joke.")
            .build();

        LlmAgent quote = LlmAgent.builder()
            .name("quote_agent")
            .model(model)
            .description("Gives inspirational quotes.")
            .instruction("Reply with exactly one short inspirational quote and its author.")
            .build();

        return LlmAgent.builder()
            .name("host")
            .model(model)
            .instruction("Transfer to the sub-agent that fits the request. "
                + "If none fits, say you cannot help with it.")
            .subAgents(joke, quote)
            .build();
    }
}
