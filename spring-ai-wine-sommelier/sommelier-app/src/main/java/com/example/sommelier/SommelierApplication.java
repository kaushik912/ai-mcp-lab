package com.example.sommelier;

import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class SommelierApplication {

	public static void main(String[] args) {
		SpringApplication.run(SommelierApplication.class, args);
	}

	/** Every tool round is another billed model call, so cap the loop. */
	@Bean
	ToolCallingManager toolCallingManager() {
		return ToolCallingManager.builder().maxTotalToolCalls(5).build();
	}
}
