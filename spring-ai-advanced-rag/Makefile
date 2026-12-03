.PHONY: pdf test run smoke eval

# Re-render src/main/resources/handbook.pdf from corpus/book.md
pdf:
	./mvnw -q compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java \
	  -Dexec.mainClass=com.example.advancedrag.ingest.HandbookPdf \
	  -Dexec.args="corpus/book.md src/main/resources/handbook.pdf"

test:
	./mvnw -q test

run:
	./mvnw spring-boot:run

# Needs the app running and a key.
smoke:
	./smoke.sh

# Needs a key. Costs embeddings plus about 80 chat calls. Report: target/eval-report.md
eval:
	./mvnw -q test -Dexcluded.groups= -Dgroups=eval
