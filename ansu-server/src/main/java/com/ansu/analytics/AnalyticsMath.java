package com.ansu.analytics;

import java.util.ArrayList;
import java.util.List;

/** 数据分析的纯计算方法：分位、比率、分桶、环比文案；便于单测。 */
public final class AnalyticsMath {

    private AnalyticsMath() {
    }

    /** 最近秩法分位：返回排序后第 ceil(n*ratio) 个值；空集返回 null，null 元素忽略。 */
    public static Integer percentile(List<Integer> values, double ratio) {
        if (values == null) {
            return null;
        }
        List<Integer> sorted = new ArrayList<>();
        for (Integer v : values) {
            if (v != null) {
                sorted.add(v);
            }
        }
        if (sorted.isEmpty()) {
            return null;
        }
        sorted.sort(Integer::compareTo);
        int index = (int) Math.ceil(sorted.size() * ratio) - 1;
        index = Math.max(0, Math.min(index, sorted.size() - 1));
        return sorted.get(index);
    }

    /** num/den 的百分比，保留 1 位小数；分母 <= 0 返回 null（不伪装成 0）。 */
    public static Double pct(int num, int den) {
        if (den <= 0) {
            return null;
        }
        return round1(num * 100.0 / den);
    }

    public static double round1(double value) {
        return Math.round(value * 10) / 10.0;
    }

    /** 耗时桶：0 = &lt;2s，1 = 2–5s，2 = 5–10s，3 = &gt;10s。 */
    public static int bucketOf(int latencyMs) {
        if (latencyMs < 2000) {
            return 0;
        }
        if (latencyMs < 5000) {
            return 1;
        }
        if (latencyMs < 10000) {
            return 2;
        }
        return 3;
    }

    /** 百分点环比短语：上一周期为空或为 0 时返回空串（无对比数据）。 */
    public static String comparePp(Double current, Double prev, int prevTotal) {
        if (current == null || prev == null || prevTotal <= 0) {
            return "";
        }
        double diff = round1(current - prev);
        if (diff > 0) {
            return "（较上期 +" + fmt(diff) + "pp）";
        }
        if (diff < 0) {
            return "（较上期 " + fmt(diff) + "pp）";
        }
        return "（较上期持平）";
    }

    private static String fmt(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(v);
    }
}