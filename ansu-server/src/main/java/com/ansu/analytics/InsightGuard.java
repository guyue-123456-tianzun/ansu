package com.ansu.analytics;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** AI 洞察输出护栏：纯文本、长度上限、禁止字符/禁词、数字必须来自统计白名单。 */
public final class InsightGuard {

    private static final Pattern NUMBER = Pattern.compile("\\d+(?:\\.\\d+)?");
    private static final String FORBIDDEN = "<>#`|[]*";
    private static final Set<String> EXCLUDED_KEYS = Set.of("gap_questions", "oos_questions");

    public record Check(boolean passed, String reason, String text) {
    }

    private InsightGuard() {
    }

    public static Check check(String raw, Set<String> allowedNumbers, List<String> bannedWords, int maxLength) {
        if (raw == null || raw.isBlank()) {
            return new Check(false, "empty", "");
        }
        String text = raw.replaceAll("\\s+", " ").trim();
        if (text.codePointCount(0, text.length()) > maxLength) {
            return new Check(false, "too_long", text);
        }
        for (int i = 0; i < text.length(); i++) {
            if (FORBIDDEN.indexOf(text.charAt(i)) >= 0) {
                return new Check(false, "forbidden_char", text);
            }
        }
        String lower = text.toLowerCase(Locale.ROOT);
        if (bannedWords != null) {
            for (String w : bannedWords) {
                if (w != null && !w.isBlank() && lower.contains(w.toLowerCase(Locale.ROOT))) {
                    return new Check(false, "banned_word:" + w, text);
                }
            }
        }
        Matcher m = NUMBER.matcher(text);
        Set<String> allowed = allowedNumbers == null ? Set.of() : allowedNumbers;
        while (m.find()) {
            if (!allowed.contains(canonicalNumber(m.group()))) {
                return new Check(false, "invented_number:" + m.group(), text);
            }
        }
        return new Check(true, "ok", text);
    }

    /** 递归收集统计快照里的全部数字作为白名单；跳过学生提问原文所在键。 */
    public static Set<String> collectNumbers(Object value) {
        Set<String> out = new HashSet<>();
        walk(value, out);
        return out;
    }

    private static void walk(Object value, Set<String> out) {
        if (value == null || value instanceof Boolean) {
            return;
        }
        if (value instanceof Number n) {
            out.add(canonicalNumber(n.toString()));
            return;
        }
        if (value instanceof Map<?, ?> map) {
            for (Map.Entry<?, ?> e : map.entrySet()) {
                if (e.getKey() != null && EXCLUDED_KEYS.contains(String.valueOf(e.getKey()))) {
                    continue;
                }
                walk(e.getValue(), out);
            }
            return;
        }
        if (value instanceof Collection<?> list) {
            for (Object v : list) {
                walk(v, out);
            }
            return;
        }
        if (value instanceof Object[] arr) {
            for (Object v : arr) {
                walk(v, out);
            }
            return;
        }
        if (value instanceof String s) {
            Matcher m = NUMBER.matcher(s);
            while (m.find()) {
                out.add(canonicalNumber(m.group()));
            }
        }
    }

    static String canonicalNumber(String token) {
        try {
            BigDecimal d = new BigDecimal(token).stripTrailingZeros();
            if (d.compareTo(BigDecimal.ZERO) == 0) {
                return "0";
            }
            return d.toPlainString();
        } catch (NumberFormatException e) {
            return token;
        }
    }
}