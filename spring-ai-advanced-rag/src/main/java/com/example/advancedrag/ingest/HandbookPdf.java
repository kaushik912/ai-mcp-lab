package com.example.advancedrag.ingest;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts.FontName;

/**
 * Build tool (`make pdf`): renders corpus/book.md to a PDF, with the running header and page numbers that
 * real documents have and ingestion must remove.
 */
public final class HandbookPdf {

	static final String HEADER = "Quillmarrow Systems Employee Benefits Handbook";

	private static final float MARGIN = 56;

	private static final float SIZE = 10;

	private static final float LEADING = 14;

	private record Line(String text, boolean bold) {
	}

	private HandbookPdf() {
	}

	public static void main(String[] args) throws IOException {
		render(Files.readString(Path.of(args[0])), Path.of(args[1]));
	}

	static void render(String markdown, Path target) throws IOException {
		var regular = new PDType1Font(FontName.HELVETICA);
		var bold = new PDType1Font(FontName.HELVETICA_BOLD);
		float width = PDRectangle.A4.getWidth() - 2 * MARGIN;
		List<Line> lines = layout(markdown, regular, width);
		int perPage = (int) ((PDRectangle.A4.getHeight() - 2 * MARGIN - 3 * LEADING) / LEADING);
		try (var document = new PDDocument()) {
			for (int from = 0, number = 1; from < lines.size(); from += perPage, number++) {
				var page = new PDPage(PDRectangle.A4);
				document.addPage(page);
				try (var out = new PDPageContentStream(document, page)) {
					float y = PDRectangle.A4.getHeight() - MARGIN;
					write(out, regular, HEADER, y);
					y -= 2 * LEADING;
					for (Line line : lines.subList(from, Math.min(from + perPage, lines.size()))) {
						if (!line.text().isEmpty()) {
							write(out, line.bold() ? bold : regular, line.text(), y);
						}
						y -= LEADING;
					}
					write(out, regular, "Page " + number, MARGIN - LEADING);
				}
			}
			Files.createDirectories(target.toAbsolutePath().getParent());
			document.save(target.toFile());
		}
	}

	private static void write(PDPageContentStream out, PDFont font, String text, float y) throws IOException {
		out.beginText();
		out.setFont(font, SIZE);
		out.newLineAtOffset(MARGIN, y);
		out.showText(text);
		out.endText();
	}

	/** Markdown paragraphs are re-wrapped to the page; headings and table rows stay on their own line. */
	private static List<Line> layout(String markdown, PDFont font, float width) throws IOException {
		List<Line> lines = new ArrayList<>();
		var paragraph = new StringBuilder();
		for (String raw : (markdown + "\n").split("\n", -1)) {
			String line = raw.strip();
			if (line.isEmpty() || line.startsWith("#") || line.startsWith("|")) {
				wrap(paragraph.toString(), font, width, lines);
				paragraph.setLength(0);
				if (line.startsWith("#")) {
					lines.add(new Line(line.replaceFirst("^#+\\s*", ""), true));
				}
				else if (line.startsWith("|")) {
					lines.add(new Line(line, false));
				}
				else if (!lines.isEmpty() && !lines.getLast().text().isEmpty()) {
					lines.add(new Line("", false));
				}
			}
			else {
				paragraph.append(paragraph.isEmpty() ? "" : " ").append(line);
			}
		}
		return lines;
	}

	private static void wrap(String paragraph, PDFont font, float width, List<Line> lines) throws IOException {
		var current = new StringBuilder();
		for (String word : paragraph.split("\\s+")) {
			String candidate = current.isEmpty() ? word : current + " " + word;
			if (!current.isEmpty() && font.getStringWidth(candidate) / 1000 * SIZE > width) {
				lines.add(new Line(current.toString(), false));
				current = new StringBuilder(word);
			}
			else {
				current = new StringBuilder(candidate);
			}
		}
		if (!current.isEmpty()) {
			lines.add(new Line(current.toString(), false));
		}
	}
}
