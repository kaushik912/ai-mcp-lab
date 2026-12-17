# ai-mcp-lab

Hands-on projects for learning AI agents, MCP, A2A and RAG, one concept at a time. Each folder is self-contained.

## Java (Spring Boot, Spring AI)

| Project | What it does |
|---|---|
| [ecommerce-ai-assistant](java/ecommerce-ai-assistant/) | Storefront and post-purchase assistant: RAG, tool calling, MCP carrier service, server-side identity, tracing |
| [spring-ai-basics](java/spring-ai-basics/) | One Spring AI concept per package and endpoint |
| [spring-ai-advanced-rag](java/spring-ai-advanced-rag/) | Chunking, modular RAG, reranking, memory and streaming, with retrieval evals |
| [spring-ai-wine-sommelier](java/spring-ai-wine-sommelier/) | Spring AI concepts on a wine review dataset, with an MCP server |
| [spring-ai-mcp-demo](java/spring-ai-mcp-demo/) | Multi-service MCP system: person and account services plus a client |
| [research-agent](java/research-agent/) | Agent with MCP tool calling, RAG and session memory |
| [research-agent-news-tool](java/research-agent-news-tool/) | MCP server exposing news search, used by `research-agent` |
| [mcp-quote-server](java/mcp-quote-server/) | MCP server exposing a random quote tool |
| [mcp-quote-client](java/mcp-quote-client/) | MCP client that lets an LLM call the quote server |
| [a2a-hello-world](java/a2a-hello-world/) | Orchestrator delegating to two agents over A2A |
| [resilience-llm-failover](java/resilience-llm-failover/) | Failover from Gemini to OpenRouter with a circuit breaker |
| [quiz-generator](java/quiz-generator/) | Generates validated multiple-choice quizzes from a topic |

## Python

| Project | What it does |
|---|---|
| [adk-workspace](python/adk-workspace/) | Google ADK experiments, including multi-agent examples |
| [langchain-learning-lab](python/langchain-learning-lab/) | Runnable LangChain and LangGraph course examples |
| [langgraph_useful](python/langgraph_useful/) | LangGraph lesson notes |
| [openapi-mcp](python/openapi-mcp/) | MCP server that turns an OpenAPI spec into agent tools |
| [py-incident-triage-agent](python/py-incident-triage-agent/) | Incident triage agent with a hand-written tool loop and mock tools |
| [weathermcp-litellm](python/weathermcp-litellm/) | MCP weather agent using LiteLLM |
| [payment-dispute-agent](python/payment-dispute-agent/) | Spec only, not built yet: payment dispute agent with LangGraph |
