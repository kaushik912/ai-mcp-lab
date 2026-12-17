package com.example.advancedrag.ingest;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.springframework.ai.reader.pdf.PagePdfDocumentReader;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

/** Concept: ingestion. PDF pages to clean text to numbered sections. No model calls. */
@Component
public class Handbook {

	public record Section(String id, String title, String body) {

		public String chapter() {
			return id.substring(0, 3);
		}

		public String text() {
			return id + " " + title + "\n" + body;
		}
	}

	private static final Pattern HEADING = Pattern.compile("^([A-Z]{3})-(\\d+)\\.(\\d+) ([A-Z].*)$");

	private static final Pattern CHAPTER = Pattern.compile("^[A-Z]{3}: .+");

	private final List<Section> sections;

	Handbook(@Value("classpath:handbook.pdf") Resource pdf) {
		this.sections = sections(clean(new PagePdfDocumentReader(pdf).read()
				.stream()
				.map(d -> d.getText())
				.collect(Collectors.joining("\n"))));
	}

	public List<Section> sections() {
		return sections;
	}

	/** NFKC folds ligatures and odd spaces; running headers, page numbers and blank lines are dropped. */
	static List<String> clean(String raw) {
		return Normalizer.normalize(raw, Normalizer.Form.NFKC)
				.lines()
				.map(line -> line.replaceAll("\\s+", " ").strip())
				.filter(line -> !line.isEmpty())
				.filter(line -> !line.equals(HandbookPdf.HEADER) && !line.matches("Page \\d+"))
				.toList();
	}

	/**
	 * A wrapped line can start with a cross-reference ("MED-3.8. Observation ..."), so a heading must also
	 * move forward in the numbering and must not end like a sentence.
	 */
	static List<Section> sections(List<String> lines) {
		List<Section> result = new ArrayList<>();
		String id = null;
		String title = null;
		var body = new ArrayList<String>();
		String chapter = "";
		int last = 0;
		for (String line : lines) {
			var heading = HEADING.matcher(line);
			boolean chapterTitle = CHAPTER.matcher(line).matches();
			boolean isHeading = false;
			if (heading.matches() && !line.endsWith(".")) {
				int order = Integer.parseInt(heading.group(2)) * 1000 + Integer.parseInt(heading.group(3));
				isHeading = heading.group(1).equals(chapter) && order > last;
				if (isHeading) {
					last = order;
				}
			}
			if (isHeading || chapterTitle) {
				if (id != null) {
					result.add(new Section(id, title, String.join("\n", body)));
				}
				body.clear();
				id = null;
				if (chapterTitle) {
					chapter = line.substring(0, 3);
					last = 0;
				}
				else {
					id = line.substring(0, line.indexOf(' '));
					title = heading.group(4);
				}
			}
			else if (id != null) {
				body.add(line);
			}
		}
		if (id != null) {
			result.add(new Section(id, title, String.join("\n", body)));
		}
		return List.copyOf(result);
	}
}
