.PHONY: test server app smoke

test:
	cd wine-mcp-server && ./mvnw -q test
	cd sommelier-app && ./mvnw -q test

server:
	cd wine-mcp-server && ./mvnw spring-boot:run

app:
	cd sommelier-app && ./mvnw spring-boot:run

# Needs both apps running and real keys. Costs a few LLM calls.
smoke:
	./smoke.sh
