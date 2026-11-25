package com.ansu.regulation;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 把规定全文切成可检索的块：
 * - 按「第 X 章 / 第 X 条」识别章节与条款号；
 * - 目标块长 600 字，硬上限 900，过短块并入下一块；
 * - 单段超长时按句号/分号切分，避免出现 3000 字的巨块；
 * - PDF 的换页符 \f 转成页码，块落在哪一页就记哪一页。
 */
public final class Chunker {

    public record Chunk(int chunkNo, String articleNo, String chapter, Integer pageNo, String content) {
    }

    private static final int TARGET = 600;
    private static final int MAX = 900;
    private static final int MIN = 120;

    private static final Pattern CHAPTER = Pattern.compile("^第[一二三四五六七八九十百千两0-9]+章[\\s、.:：]?.*$");
    private static final Pattern ARTICLE = Pattern.compile("^(第[一二三四五六七八九十百千两0-9]+条)[\\s、.:：]?.*$");

    private Chunker() {
    }

    public static List<Chunk> chunk(String rawText) {
        List<Chunk> chunks = new ArrayList<>();
        if (rawText == null || rawText.isBlank()) {
            return chunks;
        }
        String text = rawText.replace("\r\n", "\n").replace('\r', '\n')
                .replace('\u00A0', ' ').replace("\u3000", " ");

        String[] pages = text.split("\f", -1);
        StringBuilder buffer = new StringBuilder();
        String bufferChapter = null;
        String bufferArticle = null;
        Integer bufferPage = null;
        int chunkNo = 1;

        for (int p = 0; p < pages.length; p++) {
            int pageNo = p + 1;
            String page = pages[p];
            String[] lines = page.split("\n");
            StringBuilder paragraph = new StringBuilder();

            for (String line : lines) {
                String trimmed = line.trim();
                if (trimmed.isEmpty()) {
                    // 空行作为段落边界
                    if (paragraph.length() > 0) {
                        Flush f = appendBlock(chunks, paragraph.toString(), buffer, bufferChapter,
                                bufferArticle, bufferPage, chunkNo);
                        buffer = f.buffer;
                        bufferChapter = f.chapter;
                        bufferArticle = f.article;
                        bufferPage = f.page;
                        chunkNo = f.chunkNo;
                        paragraph.setLength(0);
                    }
                    continue;
                }

                Matcher chapter = CHAPTER.matcher(trimmed);
                if (chapter.matches() && trimmed.length() <= 40) {
                    // 新章节前先落盘，避免章节标题挂到上一章
                    if (paragraph.length() > 0) {
                        Flush f = appendBlock(chunks, paragraph.toString(), buffer, bufferChapter,
                                bufferArticle, bufferPage, chunkNo);
                        buffer = f.buffer;
                        bufferChapter = f.chapter;
                        bufferArticle = f.article;
                        bufferPage = f.page;
                        chunkNo = f.chunkNo;
                        paragraph.setLength(0);
                    }
                    if (buffer.length() > 0) {
                        Flush f = flush(chunks, buffer, bufferChapter, bufferArticle, bufferPage, chunkNo);
                        chunkNo = f.chunkNo;
                        buffer = f.buffer;
                    }
                    bufferChapter = trimmed;
                    bufferArticle = null;
                    bufferPage = pageNo;
                }

                Matcher article = ARTICLE.matcher(trimmed);
                if (article.matches()) {
                    if (paragraph.length() > 0) {
                        Flush f = appendBlock(chunks, paragraph.toString(), buffer, bufferChapter,
                                bufferArticle, bufferPage, chunkNo);
                        buffer = f.buffer;
                        bufferChapter = f.chapter;
                        bufferArticle = f.article;
                        bufferPage = f.page;
                        chunkNo = f.chunkNo;
                        paragraph.setLength(0);
                    }
                    if (buffer.length() >= MIN) {
                        Flush f = flush(chunks, buffer, bufferChapter, bufferArticle, bufferPage, chunkNo);
                        chunkNo = f.chunkNo;
                        buffer = f.buffer;
                    }
                    bufferArticle = article.group(1);
                    if (bufferPage == null) {
                        bufferPage = pageNo;
                    }
                }

                if (paragraph.length() > 0) {
                    paragraph.append('\n');
                }
                paragraph.append(trimmed);
            }

            if (paragraph.length() > 0) {
                Flush f = appendBlock(chunks, paragraph.toString(), buffer, bufferChapter,
                        bufferArticle, bufferPage, chunkNo);
                buffer = f.buffer;
                bufferChapter = f.chapter;
                bufferArticle = f.article;
                bufferPage = f.page;
                chunkNo = f.chunkNo;
            }
        }

        if (buffer.length() > 0) {
            flush(chunks, buffer, bufferChapter, bufferArticle, bufferPage, chunkNo);
        }
        return relabel(chunks);
    }

    private static final Pattern ARTICLE_INLINE = Pattern.compile("(第[一二三四五六七八九十百千两0-9]+条)");
    private static final Pattern CHAPTER_INLINE =
            Pattern.compile("(第[一二三四五六七八九十百千两0-9]+章[^\\n]{0,20})");

    /** 块的条号取块内第一条（而不是最后一条），避免「第一条的内容挂第二条的号」。 */
    private static List<Chunk> relabel(List<Chunk> chunks) {
        List<Chunk> result = new ArrayList<>(chunks.size());
        for (Chunk chunk : chunks) {
            String content = chunk.content();
            Matcher article = ARTICLE_INLINE.matcher(content);
            Matcher chapter = CHAPTER_INLINE.matcher(content);
            String articleNo = article.find() ? article.group(1) : chunk.articleNo();
            String chapterName = chapter.find() ? chapter.group(1).trim() : chunk.chapter();
            result.add(new Chunk(chunk.chunkNo(), articleNo, chapterName, chunk.pageNo(), content));
        }
        // 页码为空（标题行等）时，向后借用最近一页的页码
        for (int i = result.size() - 2; i >= 0; i--) {
            if (result.get(i).pageNo() == null) {
                Integer nextPage = result.get(i + 1).pageNo();
                Chunk c = result.get(i);
                result.set(i, new Chunk(c.chunkNo(), c.articleNo(), c.chapter(), nextPage, c.content()));
            }
        }
        return result;
    }

    private record Flush(StringBuilder buffer, String chapter, String article, Integer page, int chunkNo) {
    }

    private static Flush appendBlock(List<Chunk> chunks, String block, StringBuilder buffer,
                                     String chapter, String article, Integer page, int chunkNo) {
        // 单段就超上限：先落盘已有内容，再把长段按句切
        if (block.length() > MAX) {
            if (buffer.length() > 0) {
                int no = flush(chunks, buffer, chapter, article, page, chunkNo).chunkNo;
                chunkNo = no;
                buffer.setLength(0);
            }
            for (String piece : splitLong(block)) {
                chunks.add(new Chunk(chunkNo++, article, chapter, page, piece));
            }
            return new Flush(buffer, chapter, article, page, chunkNo);
        }
        if (buffer.length() + block.length() + 1 > MAX && buffer.length() >= MIN) {
            chunkNo = flush(chunks, buffer, chapter, article, page, chunkNo).chunkNo;
            buffer.setLength(0);
        }
        if (buffer.length() > 0) {
            buffer.append('\n');
        }
        buffer.append(block);
        return new Flush(buffer, chapter, article, page, chunkNo);
    }

    /** 落盘当前缓冲并清空；返回同一个 StringBuilder，调用方可继续复用。 */
    private static Flush flush(List<Chunk> chunks, StringBuilder buffer, String chapter,
                               String article, Integer page, int chunkNo) {
        String content = buffer.toString().trim();
        if (!content.isEmpty()) {
            chunks.add(new Chunk(chunkNo++, article, chapter, page, content));
        }
        buffer.setLength(0);
        return new Flush(buffer, chapter, article, page, chunkNo);
    }

    private static List<String> splitLong(String block) {
        List<String> pieces = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        int start = 0;
        for (int i = 0; i < block.length(); i++) {
            char c = block.charAt(i);
            current.append(c);
            boolean boundary = c == '。' || c == '；' || c == '！' || c == '？' || c == ';' || c == '\n';
            if (boundary && current.length() >= TARGET) {
                pieces.add(current.toString().trim());
                current.setLength(0);
                start = i;
            }
        }
        if (current.length() > 0) {
            String tail = current.toString().trim();
            if (!tail.isEmpty()) {
                if (pieces.isEmpty() || tail.length() >= 40) {
                    pieces.add(tail);
                } else {
                    pieces.set(pieces.size() - 1, pieces.get(pieces.size() - 1) + tail);
                }
            }
        }
        return pieces;
    }
}
