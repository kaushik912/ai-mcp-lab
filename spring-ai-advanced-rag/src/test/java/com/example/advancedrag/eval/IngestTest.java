package com.example.advancedrag.eval;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import com.example.advancedrag.ingest.Chunker;
import com.example.advancedrag.ingest.Handbook;

import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.VectorStore;

/** The PDF round trip must not lose sections or evidence. No model calls. */
@SpringBootTest(properties = { "spring.ai.model.chat=openai", "spring.ai.model.embedding=none" })
class IngestTest {

	@Autowired
	Handbook handbook;

	@Autowired
	Chunker chunker;

	@MockitoBean
	EmbeddingModel embeddingModel;

	@MockitoBean(name = "vectorStore")
	VectorStore vectorStore;

	@Test
	void sectionsMatchTheSourceBook() throws IOException {
		List<String> expected = Files.readAllLines(Path.of("corpus/book.md"))
				.stream()
				.filter(line -> line.startsWith("## "))
				.map(line -> line.split(" ")[1])
				.toList();
		assertThat(handbook.sections()).extracting(Handbook.Section::id).containsExactlyElementsOf(expected);
	}

	@Test
	void everyEvidenceQuoteSurvivesInItsSection() {
		for (var q : EvalSupport.questions()) {
			for (int i = 0; i < q.evidence().size(); i++) {
				String id = q.expected_sections().get(i);
				var section = handbook.sections().stream().filter(s -> s.id().equals(id)).findFirst().orElseThrow();
				assertThat(EvalSupport.key(section.text())).as(q.id() + " " + id)
						.contains(EvalSupport.key(q.evidence().get(i)));
			}
		}
	}

	@Test
	void noPageFurnitureLeft() {
		assertThat(handbook.sections()).noneMatch(s -> s.body().matches("(?s).*(^|\\n)Page \\d+(\\n|$).*"))
				.noneMatch(s -> s.body().contains("Quillmarrow Systems Employee Benefits Handbook"));
	}

	@Test
	void tokenChunksKnowTheirSections() {
		List<Document> chunks = chunker.chunks(Chunker.Strategy.TOKEN, 150);
		assertThat(chunks).allSatisfy(d -> assertThat((String) d.getMetadata().get("sections")).matches("[A-Z]{3}-.*"));
		assertThat((String) chunks.getFirst().getMetadata().get("sections")).startsWith("MED-1.1");
		assertThat((String) chunks.getLast().getMetadata().get("sections")).endsWith("CIR-5.1");
	}
}
