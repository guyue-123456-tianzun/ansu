package com.ansu.analytics;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AnalyticsMathTest {

    @Test
    void percentileUsesNearestRank() {
        assertThat(AnalyticsMath.percentile(List.of(10, 20, 30, 40, 50), 0.95)).isEqualTo(50);
        assertThat(AnalyticsMath.percentile(List.of(7), 0.95)).isEqualTo(7);
        assertThat(AnalyticsMath.percentile(List.of(50, 10, 30), 0.5)).isEqualTo(30);
        List<Integer> hundred = new ArrayList<>();
        for (int i = 1; i <= 100; i++) {
            hundred.add(i);
        }
        assertThat(AnalyticsMath.percentile(hundred, 0.95)).isEqualTo(95);
    }

    @Test
    void percentileIgnoresNullsAndEmpty() {
        assertThat(AnalyticsMath.percentile(List.of(), 0.95)).isNull();
        assertThat(AnalyticsMath.percentile(null, 0.95)).isNull();
        assertThat(AnalyticsMath.percentile(Arrays.asList(100, null, 200), 0.95)).isEqualTo(200);
    }

    @Test
    void pctReturnsNullOnZeroDenominator() {
        assertThat(AnalyticsMath.pct(1, 3)).isEqualTo(33.3);
        assertThat(AnalyticsMath.pct(2, 2)).isEqualTo(100.0);
        assertThat(AnalyticsMath.pct(0, 0)).isNull();
        assertThat(AnalyticsMath.pct(5, 0)).isNull();
    }

    @Test
    void bucketBoundaries() {
        assertThat(AnalyticsMath.bucketOf(0)).isEqualTo(0);
        assertThat(AnalyticsMath.bucketOf(1999)).isEqualTo(0);
        assertThat(AnalyticsMath.bucketOf(2000)).isEqualTo(1);
        assertThat(AnalyticsMath.bucketOf(4999)).isEqualTo(1);
        assertThat(AnalyticsMath.bucketOf(5000)).isEqualTo(2);
        assertThat(AnalyticsMath.bucketOf(9999)).isEqualTo(2);
        assertThat(AnalyticsMath.bucketOf(10000)).isEqualTo(3);
    }

    @Test
    void comparePpHandlesEdgeCases() {
        assertThat(AnalyticsMath.comparePp(55.6, 50.0, 74)).isEqualTo("（较上期 +5.6pp）");
        assertThat(AnalyticsMath.comparePp(44.6, 50.0, 74)).isEqualTo("（较上期 -5.4pp）");
        assertThat(AnalyticsMath.comparePp(50.0, 50.0, 74)).isEqualTo("（较上期持平）");
        assertThat(AnalyticsMath.comparePp(50.0, 50.0, 0)).isEmpty();
        assertThat(AnalyticsMath.comparePp(null, 50.0, 74)).isEmpty();
        assertThat(AnalyticsMath.comparePp(50.0, null, 74)).isEmpty();
    }
}