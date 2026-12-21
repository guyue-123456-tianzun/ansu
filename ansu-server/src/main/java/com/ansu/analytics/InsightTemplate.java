package com.ansu.analytics;

import java.util.List;
import java.util.Map;

/** 规则模板摘要：模型不可用或护栏不通过时的兜底文案，所有数字直接取自统计快照。 */
public final class InsightTemplate {

    private InsightTemplate() {
    }

    /** 数据分析页洞察卡片的兜底摘要。 */
    public static String render(Map<String, Object> p) {
        int days = intOf(p.get("window_days"));
        int total = intOf(p.get("total"));
        if (total <= 0) {
            return "近 " + days + " 天暂无提问记录。";
        }
        StringBuilder sb = new StringBuilder();
        sb.append("近 ").append(days).append(" 天共 ").append(total).append(" 次提问");
        Double hit = dbl(p.get("hit_rate"));
        if (hit != null) {
            sb.append("，整体命中率 ").append(fmt(hit)).append("%")
                    .append(AnalyticsMath.comparePp(hit, dbl(p.get("prev_hit_rate")), intOf(p.get("prev_total"))));
        }
        Double reg = dbl(p.get("regulation_hit_rate"));
        if (reg != null) {
            sb.append("，规定命中率 ").append(fmt(reg)).append("%")
                    .append(AnalyticsMath.comparePp(reg, dbl(p.get("prev_regulation_hit_rate")), intOf(p.get("prev_total"))));
        }
        sb.append("。");
        Map<?, ?> top = firstMap(p.get("top_articles"));
        if (top != null) {
            sb.append("被引用最多的是《").append(docTitle(top)).append("》")
                    .append(str(top.get("article_no")))
                    .append("（").append(intOf(top.get("count"))).append(" 次）。");
        }
        int down = intOf(p.get("down"));
        if (down > 0) {
            sb.append("点踩 ").append(down).append(" 次");
            Map<?, ?> reason = firstMap(p.get("down_reasons"));
            if (reason != null && !str(reason.get("reason")).isEmpty()) {
                sb.append("，主要原因：").append(str(reason.get("reason")));
            }
            sb.append("。");
        }
        return sb.toString();
    }

    /** 简报「问答质量」段的兜底摘要：来自任意统计区间的 qa 统计（无环比）。 */
    public static String renderRange(Map<String, Object> stats) {
        int total = intOf(stats.get("total"));
        if (total <= 0) {
            return "统计区间暂无提问记录。";
        }
        StringBuilder sb = new StringBuilder();
        sb.append("共 ").append(total).append(" 次提问");
        Double hit = dbl(stats.get("hit_rate"));
        if (hit != null) {
            sb.append("，整体命中率 ").append(fmt(hit)).append("%");
        }
        Double reg = dbl(stats.get("regulation_hit_rate"));
        if (reg != null) {
            sb.append("，规定命中率 ").append(fmt(reg)).append("%");
        }
        sb.append("。");
        Map<?, ?> gap = stats.get("top_gap") instanceof Map<?, ?> m && !m.isEmpty() ? m : null;
        if (gap != null) {
            sb.append("被引用最多的是《").append(docTitle(gap)).append("》")
                    .append(str(gap.get("article_no")))
                    .append("（").append(intOf(gap.get("count"))).append(" 次）。");
        }
        int down = intOf(stats.get("down"));
        if (down > 0) {
            sb.append("点踩 ").append(down).append(" 次");
            Map<?, ?> r = stats.get("top_reason") instanceof Map<?, ?> m && !m.isEmpty() ? m : null;
            if (r != null && !str(r.get("reasons")).isEmpty()) {
                sb.append("，主要原因：").append(str(r.get("reasons")));
            }
            sb.append("。");
        }
        return sb.toString();
    }

    private static Map<?, ?> firstMap(Object value) {
        if (value instanceof List<?> list && !list.isEmpty() && list.get(0) instanceof Map<?, ?> m) {
            return m;
        }
        if (value instanceof Map<?, ?> m) {
            return m.isEmpty() ? null : m;
        }
        return null;
    }

    private static String docTitle(Map<?, ?> m) {
        String doc = str(m.get("document_title"));
        return doc.isEmpty() ? "未命名规定" : doc;
    }

    private static int intOf(Object v) {
        return v instanceof Number n ? n.intValue() : 0;
    }

    private static Double dbl(Object v) {
        return v instanceof Number n ? n.doubleValue() : null;
    }

    private static String str(Object v) {
        return v == null ? "" : String.valueOf(v);
    }

    private static String fmt(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(v);
    }
}