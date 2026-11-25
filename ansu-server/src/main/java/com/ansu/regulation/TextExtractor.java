package com.ansu.regulation;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** 从 PDF / DOCX / TXT / MD 里抽纯文本；PDF 用换页符 \f 保留页码边界。 */
public final class TextExtractor {

    public record Extracted(String text, int pageCount) {
    }

    private TextExtractor() {
    }

    public static Extracted extract(Path path, String fileType) {
        String type = fileType == null ? "" : fileType.toLowerCase();
        try {
            return switch (type) {
                case "pdf" -> extractPdf(path);
                case "docx" -> extractDocx(path);
                case "txt", "md", "markdown" -> extractPlain(path);
                default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "暂不支持的文件类型：" + fileType + "（支持 pdf / docx / txt / md）");
            };
        } catch (ResponseStatusException e) {
            throw e;
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "文档解析失败：" + e.getMessage());
        }
    }

    private static Extracted extractPlain(Path path) throws IOException {
        byte[] bytes = Files.readAllBytes(path);
        String text = new String(bytes, StandardCharsets.UTF_8);
        if (text.indexOf('\uFFFD') >= 0) {
            text = new String(bytes, java.nio.charset.Charset.forName("GB18030"));
        }
        return new Extracted(text, 1);
    }

    private static Extracted extractPdf(Path path) throws IOException {
        try (InputStream in = Files.newInputStream(path); PDDocument doc = PDDocument.load(in)) {
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            stripper.setLineSeparator("\n");
            stripper.setParagraphEnd("\n");
            stripper.setPageEnd("\f");
            String text = stripper.getText(doc);
            return new Extracted(text, doc.getNumberOfPages());
        }
    }

    private static Extracted extractDocx(Path path) throws IOException {
        try (InputStream in = Files.newInputStream(path); XWPFDocument doc = new XWPFDocument(in)) {
            StringBuilder sb = new StringBuilder();
            for (XWPFParagraph p : doc.getParagraphs()) {
                String line = p.getText();
                if (line != null && !line.isBlank()) {
                    sb.append(line.trim()).append('\n');
                }
            }
            for (XWPFTable table : doc.getTables()) {
                for (XWPFTableRow row : table.getRows()) {
                    List<XWPFTableCell> cells = row.getTableCells();
                    StringBuilder line = new StringBuilder();
                    for (XWPFTableCell cell : cells) {
                        if (line.length() > 0) {
                            line.append(" | ");
                        }
                        line.append(cell.getText().replace('\n', ' ').trim());
                    }
                    if (line.length() > 0) {
                        sb.append(line).append('\n');
                    }
                }
            }
            return new Extracted(sb.toString(), 1);
        }
    }
}
