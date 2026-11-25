package com.ansu.quiz;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 规则出题器：只依据条款原文出题，保证每题都能回到原文。
 *
 * 三类模板：
 * 1) 数值填空：条款里有秒/分钟/小时/W/mA/℃/分/次，挖空后给 4 个候选值；
 * 2) 禁止行为：条款含禁止/不得/严禁，选项为「被禁止的事」+ 3 个「应做的事」；
 * 3) 条款定位：引用条款开头 24 字，问出自哪一条（兜底题型）。
 *
 * 生成后做自动校验（见 {@link #validate}），不通过的题不进卷。
 */
public final class QuestionGenerator {

    public record Clause(long chunkId, String article, String chapter, String content) {
    }

    public record Candidate(String stem, List<String> options, int answerIndex, String explanation,
                            String sourceQuote, String difficulty, String topic, long chunkId,
                            List<String> flags) {
        public boolean hardValid() {
            return flags.stream().noneMatch(f -> f.startsWith("丢"));
        }
    }

    private static final Pattern NUMBER = Pattern.compile("(\\d+(?:\\.\\d+)?)\\s*(秒|分钟|小时|mA|W|℃|分|次)");
    private static final Pattern PROHIBIT = Pattern.compile("(禁止|不得|严禁|不允许)([^。；\\n]{4,80})");
    private static final Pattern DUTY = Pattern.compile("(应当|须|应)([^。；\\n]{4,60})");
    private static final Pattern ABSOLUTE = Pattern.compile("保证|绝对|必然|一定会");
    private static final List<String> FALLBACK_DUTIES = List.of(
            "离开宿舍时关闭非必要电器电源",
            "发现插座发烫、有焦味时停用并报修",
            "饮水机使用专用回路并校验额定功率",
            "吹风机仅在洗漱时段使用");

    private QuestionGenerator() {
    }

    public static List<Candidate> generate(List<Clause> clauses, int need) {
        List<Candidate> numeric = new ArrayList<>();
        List<Candidate> prohibit = new ArrayList<>();
        List<Candidate> article = new ArrayList<>();

        Map<String, Set<String>> valuesByUnit = collectValues(clauses);
        List<String> duties = collectDuties(clauses);
        List<String> articleNos = clauses.stream().map(Clause::article).filter(a -> a != null && !a.isBlank())
                .distinct().toList();

        for (Clause clause : clauses) {
            numeric.addAll(numericCandidates(clause, valuesByUnit));
            Candidate p = prohibitCandidate(clause, duties);
            if (p != null) {
                prohibit.add(p);
            }
            Candidate a = articleCandidate(clause, articleNos);
            if (a != null) {
                article.add(a);
            }
        }

        // 三类题轮流出，避免一张卷全是「补全空缺」同一种问法
        List<Candidate> ordered = new ArrayList<>();
        int iNum = 0;
        int iPro = 0;
        int iArt = 0;
        while (ordered.size() < need + 4
                && (iNum < numeric.size() || iPro < prohibit.size() || iArt < article.size())) {
            if (iNum < numeric.size()) {
                ordered.add(numeric.get(iNum++));
            }
            if (iPro < prohibit.size()) {
                ordered.add(prohibit.get(iPro++));
            }
            if (iArt < article.size()) {
                ordered.add(article.get(iArt++));
            }
        }

        // 去重（同题干或同原文只留一条）并过滤硬失败
        List<Candidate> result = new ArrayList<>();
        Set<String> stems = new LinkedHashSet<>();
        Set<String> quotes = new LinkedHashSet<>();
        for (Candidate c : ordered) {
            if (!c.hardValid()) {
                continue;
            }
            String stemKey = normalize(c.stem());
            String quoteKey = normalize(c.sourceQuote());
            if (stems.contains(stemKey) || quotes.contains(quoteKey)) {
                continue;
            }
            stems.add(stemKey);
            quotes.add(quoteKey);
            result.add(c);
            if (result.size() >= need) {
                break;
            }
        }
        return result;
    }

    private static List<Candidate> limit(List<Candidate> list, int max) {
        return list.size() <= max ? list : new ArrayList<>(list.subList(0, max));
    }

    private static Map<String, Set<String>> collectValues(List<Clause> clauses) {
        Map<String, Set<String>> map = new java.util.LinkedHashMap<>();
        for (Clause clause : clauses) {
            Matcher m = NUMBER.matcher(clause.content());
            while (m.find()) {
                map.computeIfAbsent(m.group(2), k -> new LinkedHashSet<>()).add(trimNumber(m.group(1)));
            }
        }
        return map;
    }

    private static List<String> collectDuties(List<Clause> clauses) {
        List<String> duties = new ArrayList<>();
        for (Clause clause : clauses) {
            Matcher m = DUTY.matcher(clause.content());
            while (m.find()) {
                String duty = clean(m.group(2));
                if (duty.length() >= 6 && duty.length() <= 40) {
                    duties.add(duty);
                }
            }
        }
        duties.addAll(FALLBACK_DUTIES);
        return duties;
    }

    private static List<Candidate> numericCandidates(Clause clause, Map<String, Set<String>> valuesByUnit) {
        List<Candidate> list = new ArrayList<>();
        Set<String> sentences = new LinkedHashSet<>(splitSentences(clause.content()));
        for (String sentence : sentences) {
            Matcher m = NUMBER.matcher(sentence);
            if (!m.find()) {
                continue;
            }
            String value = trimNumber(m.group(1));
            String unit = m.group(2);
            String blanked = sentence.substring(0, m.start()) + "____" + sentence.substring(m.end());
            blanked = clean(blanked);
            if (blanked.length() < 12) {
                continue;
            }

            Set<String> pool = new LinkedHashSet<>(valuesByUnit.getOrDefault(unit, Set.of()));
            pool.remove(value);
            List<String> distractors = new ArrayList<>(pool).subList(0, Math.min(3, pool.size()));
            double v = Double.parseDouble(value);
            for (int i = 0; distractors.size() < 3 && i < 6; i++) {
                String candidate = switch (i) {
                    case 0 -> trimNumber(String.valueOf(v * 2));
                    case 1 -> trimNumber(String.valueOf(v / 2));
                    case 2 -> trimNumber(String.valueOf(v + 10));
                    case 3 -> trimNumber(String.valueOf(Math.max(1, v - 5)));
                    case 4 -> trimNumber(String.valueOf(v * 3));
                    default -> trimNumber(String.valueOf(v + 1));
                };
                if (!candidate.equals(value) && !distractors.contains(candidate)) {
                    distractors.add(candidate);
                }
            }
            if (distractors.size() < 3) {
                continue;
            }

            List<String> options = new ArrayList<>();
            options.add(value + unit);
            for (String d : distractors) {
                options.add(d + unit);
            }
            String articleAtSentence = articleAt(clause.content(), clause.content().indexOf(sentence));
            String articleLabel = articleAtSentence != null ? articleAtSentence : clause.article();
            String stem = "根据《规定》" + (articleLabel == null ? "" : articleLabel + "，")
                    + "补全下列条款的空缺处：" + blanked;
            List<String> flags = new ArrayList<>();
            Candidate c = new Candidate(stem, options, 0, "原文：" + clean(sentence), clean(sentence),
                    "easy", unitTopic(unit), clause.chunkId(), flags);
            c = validate(c, clause.content());
            if (c != null) {
                list.add(c);
            }
            if (list.size() >= 2) {
                break;
            }
        }
        return list;
    }

    private static Candidate prohibitCandidate(Clause clause, List<String> duties) {
        Matcher m = PROHIBIT.matcher(clause.content());
        if (!m.find()) {
            return null;
        }
        String forbidden = clean(m.group(2));
        if (forbidden.length() < 6) {
            return null;
        }
        if (forbidden.length() > 34) {
            forbidden = forbidden.substring(0, 32) + "…";
        }
        List<String> options = new ArrayList<>();
        options.add(forbidden);
        int i = 0;
        while (options.size() < 4 && i < duties.size()) {
            String duty = duties.get(i++);
            if (!duty.equals(forbidden) && !options.contains(duty)) {
                options.add(duty);
            }
        }
        if (options.size() < 4) {
            return null;
        }
        String sentence = sentenceOf(clause.content(), m.start());
        String articleAtHit = articleAt(clause.content(), m.start());
        Candidate c = new Candidate("根据规定，宿舍内下列哪项行为被明确禁止？", options, 0,
                "原文：" + sentence, sentence, "medium", "禁止行为", clause.chunkId(), new ArrayList<>());
        return validate(c, clause.content());
    }

    private static Candidate articleCandidate(Clause clause, List<String> articleNos) {
        if (clause.article() == null || clause.article().isBlank() || articleNos.size() < 4) {
            return null;
        }
        String correctArticle = articleAt(clause.content(), 0);
        if (correctArticle == null) {
            correctArticle = clause.article();
        }
        String quote = clean(clause.content());
        if (quote.length() < 16 || correctArticle == null) {
            return null;
        }
        quote = quote.substring(0, Math.min(24, quote.length()));
        List<String> others = new ArrayList<>();
        for (String no : articleNos) {
            if (!no.equals(correctArticle) && others.size() < 3) {
                others.add(no);
            }
        }
        if (others.size() < 3) {
            return null;
        }
        List<String> options = new ArrayList<>();
        options.add(correctArticle);
        options.addAll(others);
        Candidate c = new Candidate("“" + quote + "……”这一规定出自本规定的哪一条？", options, 0,
                "原文：本条即 " + correctArticle, quote, "easy", "条款定位", clause.chunkId(), new ArrayList<>());
        return validate(c, clause.content());
    }

    /** 自动校验：硬失败返回 null；有疑点则带 flags 交给人工。 */
    public static Candidate validate(Candidate c, String sourceText) {
        List<String> flags = new ArrayList<>(c.flags());
        if (c.options() == null || c.options().size() != 4) {
            return null;
        }
        Set<String> normalized = new LinkedHashSet<>();
        for (String opt : c.options()) {
            String n = normalize(opt);
            if (n.isEmpty()) {
                return null;
            }
            if (!normalized.add(n)) {
                return null;
            }
            if (n.contains("以上都对") || n.contains("以上都不对") || n.contains("都正确")) {
                return null;
            }
        }
        if (c.answerIndex() < 0 || c.answerIndex() > 3) {
            return null;
        }
        if (c.stem() == null || c.stem().length() < 8 || c.stem().length() > 160) {
            return null;
        }
        if (ABSOLUTE.matcher(c.stem()).find() || ABSOLUTE.matcher(c.options().get(c.answerIndex())).find()) {
            flags.add("疑：绝对化表述");
        }
        String quote = normalize(c.sourceQuote());
        if (quote.isEmpty() || !normalize(sourceText).contains(quote)) {
            return null;
        }
        int maxLen = c.options().stream().mapToInt(String::length).max().orElse(0);
        int answerLen = c.options().get(c.answerIndex()).length();
        if (maxLen > answerLen * 2 + 4) {
            flags.add("疑：正确项明显偏短");
        }
        return new Candidate(c.stem(), c.options(), c.answerIndex(), c.explanation(),
                c.sourceQuote(), c.difficulty(), c.topic(), c.chunkId(), flags);
    }

    /** 打散正确项位置，让 A/B/C/D 分布均匀；rotation 由调用方给（0-3）。 */
    public static Candidate rotate(Candidate c, int rotation) {
        int shift = ((rotation % 4) + 4) % 4;
        if (shift == 0) {
            return c;
        }
        List<String> options = new ArrayList<>(c.options());
        List<String> rotated = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            rotated.add(options.get((i + shift) % 4));
        }
        int newAnswer = (c.answerIndex() - shift + 4) % 4;
        return new Candidate(c.stem(), rotated, newAnswer, c.explanation(), c.sourceQuote(),
                c.difficulty(), c.topic(), c.chunkId(), c.flags());
    }

    private static List<String> splitSentences(String text) {
        List<String> result = new ArrayList<>();
        for (String part : text.split("[。；\\n]")) {
            String s = clean(part);
            if (s.length() >= 8) {
                result.add(s);
            }
        }
        return result;
    }

    private static String sentenceOf(String text, int index) {
        int start = Math.max(text.lastIndexOf('。', index) + 1, 0);
        int end = text.indexOf('。', index);
        if (end < 0) {
            end = text.length();
        }
        return clean(text.substring(start, Math.min(end + 1, text.length())));
    }

    /** 返回 index 之前最近的一条「第 X 条」。 */
    private static String articleAt(String content, int index) {
        if (content == null || index < 0) {
            return null;
        }
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("(第[一二三四五六七八九十百千两0-9]+条)").matcher(content);
        String found = null;
        while (m.find() && m.start() <= index) {
            found = m.group(1);
        }
        return found;
    }

    private static String unitTopic(String unit) {
        return switch (unit) {
            case "秒", "分钟", "小时" -> "时限";
            case "W" -> "功率";
            case "mA" -> "漏电";
            case "℃" -> "温度";
            case "分" -> "信用分";
            default -> "次数";
        };
    }

    private static String trimNumber(String raw) {
        if (raw == null) {
            return "";
        }
        if (raw.endsWith(".0")) {
            return raw.substring(0, raw.length() - 2);
        }
        return raw;
    }

    private static String clean(String s) {
        return s == null ? "" : s.replaceAll("\\s+", " ").trim();
    }

    private static String normalize(String s) {
        return clean(s).replaceAll("[\\s，。；：、“”‘’（）()《》]", "").toLowerCase();
    }
}
