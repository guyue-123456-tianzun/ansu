package com.ansu.quiz;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 规则出题器：只依据条款原文出题，保证每题都能回到原文。
 *
 * 题型：
 * 1) 数值填空：条款里有秒/分钟/小时/W/mA/℃/分/次，挖空后给 4 个候选值；
 * 2) 禁止行为：条款含禁止/不得/严禁，选项为「被禁止的事」+ 3 个「应做的事」；
 * 3) 违规电器识别：从违规电器目录中抽取具体电器，干扰项取允许使用的合规电器；
 * 4) 条款定位：引用条款原文，问出自哪一条（兜底题型，控制占比不超过 20%）。
 *
 * 生成后做自动校验（见 {@link #validate}），不通过的题不进卷；
 * 支持排除近期已出过的题干并随机打乱，保证每次生成的题目有明显变化。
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

    private static final Pattern NUMBER = Pattern.compile("(\\d+(?:\\.\\d+)?)\\s*(mAh|秒|分钟|小时|mA|W|℃|分|次)");
    private static final Pattern PROHIBIT = Pattern.compile("(禁止|不得(?!超过)|严禁|不允许)([^。；，\\n：]{4,80})");
    private static final Pattern DUTY = Pattern.compile("(应当|须|应)([^。；\\n]{4,60})");
    private static final Pattern ABSOLUTE = Pattern.compile("保证|绝对|必然|一定会");
    private static final List<String> FALLBACK_DUTIES = List.of(
            "离开宿舍时关闭非必要电器电源",
            "发现插座发烫、有焦味时停用并报修",
            "饮水机使用专用回路并校验额定功率",
            "吹风机仅在洗漱时段使用");

    /** 允许在宿舍使用的合规设备，用作「违规电器识别」的干扰项。 */
    private static final List<String> ALLOWED_DEVICES = List.of(
            "台灯", "电风扇", "加湿器", "空气净化器", "电子阅读器", "显示器",
            "手机原装充电器", "笔记本电脑", "合规电蚊香液", "带总控开关的插线板");

    private QuestionGenerator() {
    }

    /** 兼容旧调用：不排除历史题目、不区分课程。 */
    public static List<Candidate> generate(List<Clause> clauses, int need) {
        return generate(clauses, need, Set.of(), new Random(), "general");
    }

    /**
     * 随机生成候选题目：各题型按比例混排，排除 excludeStems 中的题干（归一化后比较），
     * 并对选项顺序做随机化，避免每次生成完全一样或正确答案总是在 A。
     */
    public static List<Candidate> generate(List<Clause> clauses, int need, Set<String> excludeStems,
                                           Random rnd, String courseType) {
        if (clauses == null || clauses.isEmpty() || need <= 0) {
            return List.of();
        }
        Map<String, Set<String>> valuesByUnit = collectValues(clauses);
        List<String> duties = collectDuties(clauses);
        List<String> articleNos = clauses.stream().map(Clause::article)
                .filter(a -> a != null && !a.isBlank()).distinct().toList();
        Set<String> allowedItems = collectListItems(clauses, true);
        Set<String> forbiddenItems = collectListItems(clauses, false);

        List<Candidate> numeric = new ArrayList<>();
        List<Candidate> prohibit = new ArrayList<>();
        List<Candidate> device = new ArrayList<>();
        List<Candidate> article = new ArrayList<>();

        for (Clause clause : clauses) {
            numeric.addAll(numericCandidates(clause, valuesByUnit, rnd));
            prohibit.addAll(prohibitCandidates(clause, duties, rnd));
            article.addAll(articleCandidates(clause, articleNos));
            device.addAll(deviceCandidates(clause, allowedItems, forbiddenItems, rnd));
        }
        Collections.shuffle(numeric, rnd);
        Collections.shuffle(prohibit, rnd);
        Collections.shuffle(device, rnd);
        Collections.shuffle(article, rnd);

        // 各题型目标占比：数值 35%、禁止行为 30%、违规识别 15%、条款定位最多 20%
        int numericCap = (int) Math.ceil(need * 0.35);
        int prohibitCap = (int) Math.ceil(need * 0.30);
        int deviceCap = (int) Math.ceil(need * 0.15);
        int articleCap = Math.max(1, need - numericCap - prohibitCap - deviceCap);

        List<List<Candidate>> pools = List.of(numeric, prohibit, device, article);
        int[] caps = {numericCap, prohibitCap, deviceCap, articleCap};
        int[] taken = new int[4];
        int[] idx = new int[4];
        List<Candidate> ordered = new ArrayList<>();
        Set<String> usedStems = new LinkedHashSet<>();
        Set<String> usedQuotes = new LinkedHashSet<>();

        boolean progress = true;
        while (ordered.size() < need && progress) {
            progress = false;
            for (int t = 0; t < pools.size() && ordered.size() < need; t++) {
                if (taken[t] >= caps[t]) {
                    continue;
                }
                List<Candidate> pool = pools.get(t);
                while (idx[t] < pool.size()) {
                    Candidate c = pool.get(idx[t]++);
                    if (!accept(c, excludeStems, usedStems, usedQuotes)) {
                        continue;
                    }
                    ordered.add(c);
                    taken[t]++;
                    progress = true;
                    break;
                }
            }
        }
        // 配额没用完时，按顺序从所有候选中补齐
        if (ordered.size() < need) {
            for (List<Candidate> pool : pools) {
                for (Candidate c : pool) {
                    if (ordered.size() >= need) {
                        break;
                    }
                    if (accept(c, excludeStems, usedStems, usedQuotes)) {
                        ordered.add(c);
                    }
                }
            }
        }
        return ordered;
    }

    private static boolean accept(Candidate c, Set<String> excludeStems,
                                  Set<String> usedStems, Set<String> usedQuotes) {
        if (c == null || !c.hardValid()) {
            return false;
        }
        String stemKey = normalizeStem(c.stem());
        if (stemKey.isEmpty() || excludeStems.contains(stemKey) || usedStems.contains(stemKey)) {
            return false;
        }
        String quoteKey = normalize(c.sourceQuote());
        if (quoteKey.isEmpty() || usedQuotes.contains(quoteKey)) {
            return false;
        }
        usedStems.add(stemKey);
        usedQuotes.add(quoteKey);
        return true;
    }

    private static Map<String, Set<String>> collectValues(List<Clause> clauses) {
        Map<String, Set<String>> map = new LinkedHashMap<>();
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

    /** 从条款的列举段落中抽取设备名（违规电器清单 / 允许使用清单）。 */
    private static Set<String> collectListItems(List<Clause> clauses, boolean allowedSection) {
        Set<String> items = new LinkedHashSet<>();
        for (Clause clause : clauses) {
            String text = clause.content();
            boolean allowedClause = text.contains("可在宿舍正常使用") || text.contains("允许在宿舍使用")
                    || text.contains("可正常使用");
            if (allowedClause != allowedSection) {
                continue;
            }
            if (!allowedSection && !text.contains("违规电器")) {
                continue;
            }
            for (String sentence : text.split("[。；\\n]")) {
                String s = clean(sentence);
                int colon = Math.max(s.indexOf('：'), s.indexOf(':'));
                String tail = null;
                if (colon >= 0 && colon < s.length() - 4) {
                    tail = s.substring(colon + 1);
                } else if (s.contains("包括")) {
                    tail = s.substring(s.indexOf("包括") + 2);
                }
                if (tail == null || !tail.contains("、")) {
                    continue;
                }
                for (String raw : tail.split("、")) {
                    String item = clean(raw).replaceAll("[等。；，,]+$", "")
                            .replaceAll("^[（(]?[一二三四五六七八九十0-9]+[）)、.]+", "").trim();
                    if (item.length() >= 2 && item.length() <= 14
                            && !item.endsWith("类") && !item.contains("等")
                            && !item.matches(".*[\\d].*")) {
                        items.add(item);
                    }
                }
            }
        }
        return items;
    }

    private static List<Candidate> numericCandidates(Clause clause, Map<String, Set<String>> valuesByUnit,
                                                     Random rnd) {
        List<Candidate> list = new ArrayList<>();
        Set<String> sentences = new LinkedHashSet<>(splitSentences(clause.content()));
        for (String sentence : sentences) {
            Matcher m = NUMBER.matcher(sentence);
            int matches = 0;
            while (m.find() && matches < 2) {
                matches++;
                String value = trimNumber(m.group(1));
                String unit = m.group(2);
                String blanked = clean(sentence.substring(0, m.start()) + "____" + sentence.substring(m.end()));
                if (blanked.length() < 12) {
                    continue;
                }
                Set<String> pool = new LinkedHashSet<>(valuesByUnit.getOrDefault(unit, Set.of()));
                pool.remove(value);
                List<String> distractors = new ArrayList<>(pool);
                Collections.shuffle(distractors, rnd);
                distractors = new ArrayList<>(distractors.subList(0, Math.min(3, distractors.size())));
                double v;
                try {
                    v = Double.parseDouble(value);
                } catch (NumberFormatException e) {
                    v = 1;
                }
                int step = 0;
                while (distractors.size() < 3 && step < 12) {
                    String candidate = switch (step++ % 6) {
                        case 0 -> trimNumber(String.valueOf(v * 2));
                        case 1 -> trimNumber(String.valueOf(v / 2));
                        case 2 -> trimNumber(String.valueOf(v + 10));
                        case 3 -> trimNumber(String.valueOf(Math.max(1, v - 5)));
                        case 4 -> trimNumber(String.valueOf(v * 3));
                        default -> trimNumber(String.valueOf(v + step));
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
                Candidate c = new Candidate(stem, options, 0, "原文：" + clean(sentence),
                        clean(sentence), "easy", unitTopic(unit), clause.chunkId(), new ArrayList<>());
                c = validate(c, clause.content());
                if (c != null) {
                    list.add(shuffleOptions(c, rnd));
                }
            }
        }
        return list;
    }

    private static List<Candidate> prohibitCandidates(Clause clause, List<String> duties, Random rnd) {
        List<Candidate> list = new ArrayList<>();
        Matcher m = PROHIBIT.matcher(clause.content());
        int count = 0;
        while (m.find() && count < 2) {
            String forbidden = clean(m.group(2));
            if (forbidden.length() < 6) {
                continue;
            }
            if (forbidden.length() > 34) {
                forbidden = forbidden.substring(0, 32) + "…";
            }
            final String forbiddenAnswer = forbidden;
            List<String> options = new ArrayList<>();
            options.add(forbiddenAnswer);
            List<String> pool = new ArrayList<>(duties);
            pool.removeIf(d -> d.equals(forbiddenAnswer) || options.contains(d));
            Collections.shuffle(pool, rnd);
            for (String duty : pool) {
                if (options.size() >= 4) {
                    break;
                }
                options.add(duty);
            }
            if (options.size() < 4) {
                continue;
            }
            String sentence = sentenceOf(clause.content(), m.start());
            String articleAtHit = articleAt(clause.content(), m.start());
            String label = location(clause, articleAtHit);
            String stem = "根据《规定》" + (label.isEmpty() ? "" : label + "，") + "下列哪项行为被明确禁止？";
            Candidate c = new Candidate(stem, options, 0, "原文：" + sentence, sentence,
                    "medium", "禁止行为", clause.chunkId(), new ArrayList<>());
            c = validate(c, clause.content());
            if (c != null) {
                list.add(shuffleOptions(c, rnd));
                count++;
            }
        }
        return list;
    }

    private static List<Candidate> articleCandidates(Clause clause, List<String> articleNos) {
        if (clause.article() == null || clause.article().isBlank() || articleNos.size() < 4) {
            return List.of();
        }
        String correctArticle = articleAt(clause.content(), 0);
        if (correctArticle == null) {
            correctArticle = clause.article();
        }
        String quote = clean(clause.content());
        if (quote.length() < 16) {
            return List.of();
        }
        quote = quote.substring(0, Math.min(24, quote.length()));
        List<String> others = new ArrayList<>();
        for (String no : articleNos) {
            if (!no.equals(correctArticle) && !others.contains(no) && others.size() < 3) {
                others.add(no);
            }
        }
        if (others.size() < 3) {
            return List.of();
        }
        List<String> options = new ArrayList<>();
        options.add(correctArticle);
        options.addAll(others);
        Candidate c = new Candidate("“" + quote + "……”这一规定出自本规定的哪一条？", options, 0,
                "原文：本条即 " + correctArticle, quote, "easy", "条款定位",
                clause.chunkId(), new ArrayList<>());
        c = validate(c, clause.content());
        return c == null ? List.of() : List.of(c);
    }

    /** 违规电器识别 / 允许电器识别：从列举清单抽取具体设备，干扰项取反侧清单。 */
    private static List<Candidate> deviceCandidates(Clause clause, Set<String> allowedItems,
                                                    Set<String> forbiddenItems, Random rnd) {
        List<Candidate> list = new ArrayList<>();
        String text = clause.content();
        String label = location(clause, null);
        boolean allowedClause = text.contains("可在宿舍正常使用") || text.contains("允许在宿舍使用")
                || text.contains("可正常使用");
        Set<String> source = allowedClause ? allowedItems : forbiddenItems;
        Set<String> distractorPool = allowedClause ? forbiddenItems : allowedItems;
        List<String> present = new ArrayList<>();
        for (String item : source) {
            if (item.length() >= 2 && text.contains(item)) {
                present.add(item);
            }
        }
        Collections.shuffle(present, rnd);
        int generated = 0;
        for (String item : present) {
            if (generated >= (allowedClause ? 1 : 2)) {
                break;
            }
            List<String> others = new ArrayList<>(distractorPool);
            others.removeIf(o -> o.equals(item) || text.contains(o));
            Collections.shuffle(others, rnd);
            if (others.size() < 3) {
                continue;
            }
            List<String> options = new ArrayList<>();
            options.add(item);
            options.addAll(others.subList(0, 3));
            String stem = allowedClause
                    ? "根据《规定》" + (label.isEmpty() ? "" : label + "，") + "下列哪项属于学校允许在宿舍正常使用的合规电器？"
                    : "根据《规定》" + (label.isEmpty() ? "" : label + "，") + "下列哪项属于宿舍禁止存放或使用的违规电器？";
            if (stem.length() > 150) {
                stem = "根据学校规定，下列哪项" + (allowedClause ? "属于允许在宿舍正常使用的合规电器？" : "属于宿舍禁止存放或使用的违规电器？");
            }
            String quote = snippetAround(text, item, 14);
            Candidate c = new Candidate(stem, options, 0, "原文：" + quote, quote,
                    allowedClause ? "easy" : "medium",
                    allowedClause ? "允许电器" : "违规电器识别",
                    clause.chunkId(), new ArrayList<>());
            c = validate(c, text);
            if (c != null) {
                list.add(shuffleOptions(c, rnd));
                generated++;
            }
        }
        return list;
    }

    private static String location(Clause clause, String articleOverride) {
        String article = articleOverride != null && !articleOverride.isBlank()
                ? articleOverride : (clause.article() == null ? "" : clause.article());
        String chapter = clause.chapter() == null ? "" : clause.chapter().trim();
        if (!chapter.isEmpty() && !article.isEmpty()) {
            return chapter + " " + article;
        }
        return !article.isEmpty() ? article : chapter;
    }

    private static String snippetAround(String text, String item, int radius) {
        int idx = text.indexOf(item);
        if (idx < 0) {
            return clean(item);
        }
        int start = Math.max(0, idx - radius);
        int end = Math.min(text.length(), idx + item.length() + radius);
        return clean(text.substring(start, end));
    }

    /** 随机打乱四个选项，同步更新正确项位置。 */
    public static Candidate shuffleOptions(Candidate c, Random rnd) {
        List<Integer> order = new ArrayList<>(List.of(0, 1, 2, 3));
        Collections.shuffle(order, rnd);
        List<String> shuffled = new ArrayList<>();
        int newAnswer = 0;
        for (int i = 0; i < order.size(); i++) {
            int src = order.get(i);
            shuffled.add(c.options().get(src));
            if (src == c.answerIndex()) {
                newAnswer = i;
            }
        }
        return new Candidate(c.stem(), shuffled, newAnswer, c.explanation(), c.sourceQuote(),
                c.difficulty(), c.topic(), c.chunkId(), c.flags());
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

    /** 去掉近似重复的题干：归一化后 bigram Jaccard ≥ 0.75 视为同一题。 */
    public static List<Candidate> dedupe(List<Candidate> candidates) {
        List<Candidate> kept = new ArrayList<>();
        List<Set<String>> grams = new ArrayList<>();
        Set<String> exact = new LinkedHashSet<>();
        for (Candidate c : candidates) {
            String norm = normalizeStem(c.stem());
            if (!exact.add(norm)) {
                continue;
            }
            Set<String> bg = bigrams(norm);
            boolean duplicate = false;
            for (Set<String> other : grams) {
                if (jaccard(bg, other) >= 0.75) {
                    duplicate = true;
                    break;
                }
            }
            if (duplicate) {
                continue;
            }
            kept.add(c);
            grams.add(bg);
        }
        return kept;
    }

    /**
     * 按难度配比选题（默认 easy 40% / medium 40% / hard 20%），不足时用其它难度补；
     * 最后轮转选项，让正确答案在 A/B/C/D 上分布均匀。
     */
    public static List<Candidate> balance(List<Candidate> candidates, int total) {
        if (candidates.size() < total) {
            return new ArrayList<>(candidates);
        }
        int easyTarget = Math.round(total * 0.4f);
        int hardTarget = Math.round(total * 0.2f);
        int mediumTarget = total - easyTarget - hardTarget;

        List<Candidate> easy = new ArrayList<>();
        List<Candidate> medium = new ArrayList<>();
        List<Candidate> hard = new ArrayList<>();
        for (Candidate c : candidates) {
            switch (c.difficulty()) {
                case "easy" -> easy.add(c);
                case "hard" -> hard.add(c);
                default -> medium.add(c);
            }
        }
        List<Candidate> easyPicked = take(easy, easyTarget);
        List<Candidate> mediumPicked = take(medium, mediumTarget);
        List<Candidate> hardPicked = take(hard, hardTarget);
        int pickedCount = easyPicked.size() + mediumPicked.size() + hardPicked.size();

        if (pickedCount < total) {
            Set<Candidate> chosen = new LinkedHashSet<>(easyPicked);
            chosen.addAll(mediumPicked);
            chosen.addAll(hardPicked);
            for (Candidate c : candidates) {
                if (pickedCount >= total) {
                    break;
                }
                if (chosen.add(c)) {
                    mediumPicked.add(c);
                    pickedCount++;
                }
            }
        }

        // 逐类交替分到 A/B 两卷，保证每卷难度配比接近，并随机打散两卷内部顺序。
        // A 卷取前 total/2 道，B 卷取后 total/2 道（见 QuizService#createPaper）。
        int half = total / 2;
        List<Candidate> paperA = new ArrayList<>();
        List<Candidate> paperB = new ArrayList<>();
        List<Candidate> sequence = new ArrayList<>();
        sequence.addAll(easyPicked);
        sequence.addAll(mediumPicked);
        sequence.addAll(hardPicked);
        for (Candidate c : sequence) {
            if (paperA.size() >= half) {
                paperB.add(c);
            } else if (paperB.size() >= half) {
                paperA.add(c);
            } else if (paperA.size() <= paperB.size()) {
                paperA.add(c);
            } else {
                paperB.add(c);
            }
        }
        Collections.shuffle(paperA);
        Collections.shuffle(paperB);
        List<Candidate> ordered = new ArrayList<>(paperA);
        ordered.addAll(paperB);
        return ordered;
    }

    private static List<Candidate> take(List<Candidate> pool, int n) {
        return new ArrayList<>(pool.subList(0, Math.min(n, pool.size())));
    }

    public static String normalizeStem(String stem) {
        return stem == null ? "" : stem.toLowerCase().replaceAll("[^\\p{IsHan}a-z0-9]", "");
    }

    private static Set<String> bigrams(String text) {
        Set<String> grams = new LinkedHashSet<>();
        for (int i = 0; i + 1 < text.length(); i++) {
            grams.add(text.substring(i, i + 2));
        }
        if (grams.isEmpty() && !text.isEmpty()) {
            grams.add(text);
        }
        return grams;
    }

    private static double jaccard(Set<String> a, Set<String> b) {
        if (a.isEmpty() || b.isEmpty()) {
            return 0;
        }
        int common = 0;
        for (String g : a) {
            if (b.contains(g)) {
                common++;
            }
        }
        return (double) common / (a.size() + b.size() - common);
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
        Matcher m = Pattern.compile("(第[一二三四五六七八九十百千两0-9]+条)").matcher(content);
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
            case "mAh" -> "电池容量";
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
