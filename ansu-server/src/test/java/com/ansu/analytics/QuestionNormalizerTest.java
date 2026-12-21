package com.ansu.analytics;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class QuestionNormalizerTest {

    @Test
    void stripsPunctuationAndWhitespace() {
        assertThat(QuestionNormalizer.normalize("晚归 怎么算？")).isEqualTo("晚归怎么算");
        assertThat(QuestionNormalizer.normalize("晚归怎么算")).isEqualTo(QuestionNormalizer.normalize("晚归怎么算！！！"));
        assertThat(QuestionNormalizer.normalize("。。。？！")).isEmpty();
        assertThat(QuestionNormalizer.normalize(null)).isEmpty();
        assertThat(QuestionNormalizer.normalize("电吹风  能用吗🙂")).isEqualTo("电吹风能用吗");
    }

    @Test
    void convertsFullWidthAndLowercases() {
        assertThat(QuestionNormalizer.normalize("ＡＢＣ１２３")).isEqualTo("abc123");
        assertThat(QuestionNormalizer.normalize("USB 插座")).isEqualTo("usb插座");
    }
}