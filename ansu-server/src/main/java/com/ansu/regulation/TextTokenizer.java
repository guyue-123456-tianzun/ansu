package com.ansu.regulation;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 中英混排的轻量分词：英文按单词，中文按二元组（bigram）。
 * 只用于关键词检索打分，不追求语言学正确性。
 */
public final class TextTokenizer {

    private static final Set<String> STOP = Set.of(
            "的", "了", "和", "与", "及", "或", "在", "是", "为", "对", "也", "都", "而", "就", "有", "不", "请", "等");

    private TextTokenizer() {
    }

    public static List<String> terms(String query) {
        if (query == null) {
            return List.of();
        }
        String q = query.toLowerCase().trim();
        if (q.isEmpty()) {
            return List.of();
        }
        Set<String> result = new LinkedHashSet<>();
        StringBuilder ascii = new StringBuilder();
        char prevCjk = 0;
        for (int i = 0; i < q.length(); i++) {
            char c = q.charAt(i);
            if (isAsciiWord(c)) {
                ascii.append(c);
                prevCjk = 0;
                continue;
            }
            if (ascii.length() > 0) {
                addWord(result, ascii.toString());
                ascii.setLength(0);
            }
            if (isCjk(c)) {
                if (prevCjk != 0) {
                    String bigram = "" + prevCjk + c;
                    if (!STOP.contains(bigram)) {
                        result.add(bigram);
                    }
                }
                prevCjk = c;
            } else {
                prevCjk = 0;
            }
        }
        if (ascii.length() > 0) {
            addWord(result, ascii.toString());
        }
        // 单字查询：补上单字，否则「电」这种查不到
        if (result.isEmpty() && q.length() == 1 && isCjk(q.charAt(0))) {
            result.add(q);
        }
        return new ArrayList<>(result);
    }

    private static void addWord(Set<String> result, String word) {
        if (word.length() >= 2 && !STOP.contains(word)) {
            result.add(word);
        }
    }

    public static int occurrences(String text, String term) {
        if (text == null || term.isEmpty()) {
            return 0;
        }
        int count = 0;
        int from = 0;
        while (true) {
            int idx = text.indexOf(term, from);
            if (idx < 0) {
                break;
            }
            count++;
            from = idx + term.length();
        }
        return count;
    }

    private static boolean isAsciiWord(char c) {
        return (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9');
    }

    private static boolean isCjk(char c) {
        return c >= 0x4E00 && c <= 0x9FFF;
    }
}
