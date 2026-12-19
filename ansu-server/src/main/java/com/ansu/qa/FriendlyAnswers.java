package com.ansu.qa;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 规则兜底回答的口语化改写：把「根据《X》第N条：第N条 原文……」模板
 * 改成先给结论/态度、再引关键句的自然说法，避免机械复述和重复条号。
 * 只做摘句与措辞变化，不新增规定里没有的内容。
 */
public final class FriendlyAnswers {

    private FriendlyAnswers() {
    }

    private static final java.util.Set<String> GENERIC_TERMS = java.util.Set.of(
            "宿舍", "舍内", "在宿", "可以", "以在", "我可", "我们", "我的", "违规", "规电", "电器",
            "器吗", "算违", "使用", "能用", "用吗", "规定", "定吗", "怎么", "什么", "多少", "哪些",
            "是否", "不能", "行不", "行的", "这个", "那个", "一下", "请问");
    private static final String[] PERMISSION = {"可以", "能不能", "能吗", "行不行", "允许", "让不让", "可不可以", "算不算", "违不违规", "违规吗", "能用", "可以带", "能带"};
    private static final String[] PROHIBIT = {"禁止", "严禁", "不得", "不准", "不许", "不能", "不可以", "禁用", "违章", "违规", "暂扣", "没收", "处分"};
    private static final String[] HOWTO = {"怎么", "如何", "怎么办", "咋办", "怎样", "咋"};
    private static final String[] NUMERIC = {"多少", "几", "多久", "什么时候", "多大", "百分之"};

    /** 回答正文 + 该摘要实际所属的条号（块跨条时以命中句所在条为准）。 */
    public record Composed(String answer, String article) {
    }

    public static Composed compose(String question, String expandedQuery, String title,
                                   String article, String content, String snippet) {
        String q = question == null ? "" : question.trim();
        String clean = cleanSource(question, expandedQuery, content, snippet);
        if (clean.isEmpty()) {
            return new Composed("这个问题我暂时没有查到很明确的规定，建议你再换个说法问问，或者联系宿管确认。", article);
        }
        String excerpt = pickExcerpt(question, expandedQuery, clean, 150);
        String actualArticle = resolveArticle(content, excerpt, article);

        boolean asksPermission = containsAny(q, PERMISSION);
        boolean prohibited = containsAny(excerpt, PROHIBIT)
                || (containsAny(clean, new String[]{"违纪处理细则", "违纪处理", "违规处理", "处分", "不得", "禁止", "严禁"})
                    && !containsAny(excerpt, new String[]{"允许", "可以", "白名单", "仅限"}));
        boolean howTo = containsAny(q, HOWTO);
        boolean numeric = containsAny(q, NUMERIC);

        String doc = "《" + title + "》" + (actualArticle == null ? "" : actualArticle);
        StringBuilder sb = new StringBuilder();

        if (asksPermission && prohibited) {
            String[] leads = {
                    "这个按规定不太行。",
                    "建议别在宿舍用。",
                    "按学校规定，这是不允许的。",
                    "这个基本不行。",
            };
            sb.append(leads[idx(q, leads.length)]);
            String[] connectors = {doc + "里写明：", doc + "明确提到，", "规定写得很清楚——" + doc + "："};
            sb.append(connectors[idx(q + "c", connectors.length)]).append(excerpt);
            String[] closers = {
                    "别抱侥幸心理，被查到是要按违规处理的。",
                    "稳妥起见还是收起来吧，查得挺严的。",
                    "想用类似的设备，最好先确认有没有3C认证和自动断电保护。",
                    "拿不准的话，用之前先问一下宿管更保险。",
            };
            sb.append(closers[idx(q + "z", closers.length)]);
        } else if (asksPermission && containsAny(excerpt, new String[]{"仅限", "须", "申请", "时段", "条件"})) {
            String[] leads = {"要看具体情况。", "这个有条件限制。", "得分情况。"};
            sb.append(leads[idx(q, leads.length)]).append(doc).append("里写的是：").append(excerpt);
            String[] closers = {"满足条件再用，别超时或用错地方。", "拿不准的话先问下宿管，免得被算违规。"};
            sb.append(closers[idx(q + "z", closers.length)]);
        } else if (howTo) {
            String[] leads = {"可以这样处理：", "按", "一般这么办："};
            int pick = idx(q, leads.length);
            if (pick == 1) {
                sb.append(doc).append("里的说法是：").append(excerpt);
            } else {
                sb.append(leads[pick]).append(excerpt);
                sb.append(doc).append("也有相关说明。");
            }
            String[] closers = {
                    "处理不了或情况严重时，第一时间联系宿管或报修。",
                    "不确定的话也可以再问我，或者直接报修。",
            };
            sb.append(closers[idx(q + "z", closers.length)]);
        } else if (numeric) {
            String[] leads = {doc + "里给了明确数字：", doc + "写的是：", "按" + doc + "："};
            sb.append(leads[idx(q, leads.length)]).append(excerpt);
            String[] closers = {
                    "注意这是总功率口径，不是单件设备的大小。",
                    "如果拿不准自己设备超不超，可以看下铭牌上的额定功率。",
                    "具体执行上如果还有疑问，可以再和宿管确认。",
            };
            sb.append(closers[idx(q + "z", closers.length)]);
        } else {
            String[] leads = {
                    "我查了下，",
                    "按",
                    "规定里是这样写的：",
                    "这个在",
            };
            int pick = idx(q, leads.length);
            if (pick == 0) {
                sb.append(leads[0]).append(doc).append("里提到：").append(excerpt);
            } else if (pick == 1) {
                sb.append("按").append(doc).append("的说法：").append(excerpt);
            } else if (pick == 2) {
                sb.append(leads[2]).append(doc).append("：").append(excerpt);
            } else {
                sb.append("这个在").append(doc).append("里有提到：").append(excerpt);
            }
            String[] closers = {
                    "还有不清楚的地方可以再问我。",
                    "具体执行细节可以找宿管确认一下。",
                    "需要的话我也可以帮你看看具体设备算不算违规。",
            };
            sb.append(closers[idx(q + "z", closers.length)]);
        }
        return new Composed(sb.toString(), actualArticle);
    }

    /** 根据命中的句子在原文中的位置，找它前面最近的「第 X 条」。 */
    private static String resolveArticle(String content, String excerpt, String fallback) {
        if (content == null || excerpt == null || excerpt.length() < 6) {
            return fallback;
        }
        String flat = content.replace("\r", " ").replace("\n", " ").replaceAll("\\s+", " ");
        String key = excerpt.replace("…", "");
        if (key.length() > 12) {
            key = key.substring(0, Math.min(16, key.length()));
        }
        int pos = flat.indexOf(key);
        if (pos < 0) {
            // 去掉开头的列表编号再找一次，如「6）」「5.」
            String k2 = key.replaceFirst("^[0-9０-９]+[）).、]\\s*", "");
            pos = flat.indexOf(k2);
        }
        if (pos < 0) {
            return fallback;
        }
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("第[一二三四五六七八九十百千两0-9]+条").matcher(flat.substring(0, pos));
        String found = null;
        while (m.find()) {
            found = m.group();
        }
        return found != null ? found : fallback;
    }

    /** 取内容/片段中信息量最大的部分，去掉 Markdown 标题、章节名与重复条号。 */
    private static String cleanSource(String question, String expandedQuery, String content, String snippet) {
        String source = snippet != null && !snippet.isBlank() ? snippet : content;
        if (source == null) {
            return "";
        }
        String s = source.replace("\r", " ").replace("\n", " ").replaceAll("\\s+", " ").trim();
        s = s.replace("**", "").replace("__", "");
        s = s.replaceAll("^[#\\s]+", "");
        s = s.replaceAll("^[-•·]\\s+", "");
        s = s.replaceAll("^…+", "").trim();
        // 去掉开头的章节标题（如「第二章 用电行为规范」）
        s = s.replaceAll("^第[一二三四五六七八九十两0-9]+章\\s*[^。；，]{0,14}?\\s+(?=第[一二三四五六七八九十两0-9]+条)", "");
        // 去掉开头重复的条号（可能是「第十五条 第十五条 ...」或「第四条 宿舍内...」）
        s = s.replaceAll("^(第[一二三四五六七八九十百千两0-9]+条)\\s*\\1?\\s*", "");
        s = s.replaceAll("^(第[一二三四五六七八九十百千两0-9]+条)\\s+", "");
        return s.trim();
    }

    /** 按问题关键词从候选条款里挑 1~2 句最相关的。 */
    private static String pickExcerpt(String question, String expandedQuery, String clean, int maxLen) {
        String[] parts = clean.split("(?<=[。；！？])");
        List<String> clauses = new ArrayList<>();
        for (String part : parts) {
            String p = part.trim();
            if (p.length() < 4) {
                continue;
            }
            // 跳过来源/免责声明/原文链接这类元信息，避免答案只念一句“以学校原文为准”
            if (p.contains("公开页面") || p.contains("公开文件") || p.contains("原文链接")
                    || p.contains("具体执行以学校原文") || p.startsWith("来源：") || p.startsWith("- 来源")
                    || p.startsWith("说明：") || p.contains("本文件为")) {
                continue;
            }
            clauses.add(p);
        }
        if (clauses.isEmpty()) {
            clauses.add(clean);
        }
        List<String> qTerms = new ArrayList<>();
        for (String t : com.ansu.regulation.TextTokenizer.terms(question == null ? "" : question)) {
            if (!GENERIC_TERMS.contains(t)) {
                qTerms.add(t);
            }
        }
        List<String> eTerms = com.ansu.regulation.TextTokenizer.terms(expandedQuery == null ? "" : expandedQuery);
        // 扩展词如果在多句里都出现（如「功率」），区分度低，权重减半
        Map<String, Integer> eFreq = new LinkedHashMap<>();
        for (String t : eTerms) {
            int f = 0;
            for (String clause : clauses) {
                if (clause.toLowerCase().contains(t)) {
                    f++;
                }
            }
            eFreq.put(t, f);
        }
        int half = Math.max(1, clauses.size() / 2);
        Map<Integer, Integer> scores = new LinkedHashMap<>();
        int bestIdx = -1;
        int bestScore = 0;
        for (int i = 0; i < clauses.size(); i++) {
            String c = clauses.get(i).toLowerCase();
            int score = 0;
            // 用户原问题的实词权重更高，扩展词只作补充，避免被同义列表带偏
            for (String t : qTerms) {
                score += com.ansu.regulation.TextTokenizer.occurrences(c, t) * 25;
            }
            for (String t : eTerms) {
                if (t.length() < 2) {
                    continue;
                }
                int f = eFreq.getOrDefault(t, 0);
                int weight = f <= half ? 2 : 1;
                score += com.ansu.regulation.TextTokenizer.occurrences(c, t) * weight;
            }
            // 带「仅限 / 须 / 禁止 / 不得」等约束词的句子通常是直接答案
            if (containsAny(c, new String[]{"仅限", "须", "禁止", "严禁", "不得", "不准", "必须", "超过", "不超过"})) {
                score += 6;
            }
            scores.put(i, score);
            if (score > bestScore) {
                bestScore = score;
                bestIdx = i;
            }
        }
        if (bestIdx < 0) {
            bestIdx = 0;
        }
        String bestClause = trimPreamble(clauses.get(bestIdx));
        clauses.set(bestIdx, bestClause);
        StringBuilder out = new StringBuilder(bestClause);
        // 只有当选中的句子很短时，才补一句相邻且同样相关的，避免答非所问的长串
        int next = bestIdx + 1;
        if (out.length() < 48 && next < clauses.size() && scores.get(next) > 0
                && out.length() + clauses.get(next).length() <= maxLen) {
            out.append(clauses.get(next));
        }
        String result = out.toString().trim();
        if (result.length() > maxLen) {
            int cut = Math.max(result.lastIndexOf('。', maxLen), Math.max(result.lastIndexOf('；', maxLen),
                    Math.max(result.lastIndexOf('，', maxLen), result.lastIndexOf('、', maxLen))));
            if (cut < 24) {
                cut = maxLen;
                while (cut > 24 && cut < result.length() && Character.isDigit(result.charAt(cut))) {
                    cut--;
                }
            }
            result = result.substring(0, cut) + "…";
        }
        if (!result.matches(".*[。；！？…]$")) {
            result = result + "。";
        }
        // 若摘句后开头仍带条号，去掉
        result = result.replaceAll("^(第[一二三四五六七八九十百千两0-9]+条)\\s*", "");
        return result;
    }

    /** 去掉「为加强……细则如下：」这类前置套话，保留冒号后的实质内容。 */
    private static String trimPreamble(String clause) {
        int colon = clause.lastIndexOf('：');
        if (colon < 0) {
            colon = clause.lastIndexOf(':');
        }
        if (colon > 0 && clause.length() - colon > 6 && colon > 24) {
            return clause.substring(colon + 1).trim();
        }
        return clause;
    }

    private static boolean containsAny(String text, String[] words) {
        if (text == null) {
            return false;
        }
        for (String w : words) {
            if (text.contains(w)) {
                return true;
            }
        }
        return false;
    }

    private static int idx(String key, int n) {
        return Math.floorMod(key == null ? 0 : key.hashCode(), n);
    }
}
