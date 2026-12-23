package com.example.a2a;

import org.a2aproject.sdk.server.agentexecution.AgentExecutor;
import org.a2aproject.sdk.spec.AgentCapabilities;
import org.a2aproject.sdk.spec.AgentCard;
import org.a2aproject.sdk.spec.AgentInterface;
import org.a2aproject.sdk.spec.AgentSkill;
import org.springaicommunity.a2a.server.executor.DefaultAgentExecutor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * One agent per running app, chosen by Spring profile ("joke" or "quote").
 * The values come from application.properties; the Spring AI A2A starter
 * serves the card and the JSON-RPC endpoint.
 */
@Configuration
public class AgentConfig {

    @Bean
    AgentCard agentCard(@Value("${agent.name}") String name,
                        @Value("${agent.description}") String description,
                        @Value("${server.port}") int port) {
        return AgentCard.builder()
            .name(name)
            .description(description)
            .version("1.0.0")
            .supportedInterfaces(List.of(new AgentInterface("JSONRPC", "http://localhost:" + port + "/")))
            .capabilities(AgentCapabilities.builder().streaming(false).build())
            .defaultInputModes(List.of("text/plain"))
            .defaultOutputModes(List.of("text/plain"))
            .skills(List.of(AgentSkill.builder()
                .id(name.toLowerCase().replace(' ', '-'))
                .name(name)
                .description(description)
                .tags(List.of("demo"))
                .build()))
            .build();
    }

    @Bean
    AgentExecutor agentExecutor(ChatClient.Builder builder,
                                @Value("${agent.instruction}") String instruction) {
        ChatClient chatClient = builder.defaultSystem(instruction).build();
        return new DefaultAgentExecutor(chatClient, (chat, context) -> chat.prompt()
            .user(DefaultAgentExecutor.extractTextFromMessage(context.getMessage()))
            .call()
            .content());
    }
}
