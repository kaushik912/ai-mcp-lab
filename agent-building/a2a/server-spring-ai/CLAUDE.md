# server-spring-ai
Framework version of `../server-handwritten` (hand-written). Joke and quote A2A agents using the Spring AI A2A starter. No orchestrator; `../client-adk` routes.

## Stack
Java 17, Spring Boot 4.1.1, Spring AI 2.0.1, `org.springaicommunity:spring-ai-a2a-server-autoconfigure` 0.4.0, Maven.

## Commands
- Run: `./mvnw spring-boot:run -Dspring-boot.run.profiles=joke` (8001) / `quote` (8002)
- Card `/.well-known/agent-card.json`, JSON-RPC `POST /` (protocol 0.3 and 1.0)

## Config
- OpenRouter via `spring.ai.openai.*`; base-url ends in `/api/v1` (Spring AI 2), model deepseek/deepseek-v4.1-flash
- Env: `OPENROUTER_API_KEY` (+ optional `OPENROUTER_MODEL`)

## Gotchas
- One `AgentCard` bean per app, hence one profile per agent
- `a2a.authorization.required=false` needed, else every request returns "Task not found"
- No Docker
