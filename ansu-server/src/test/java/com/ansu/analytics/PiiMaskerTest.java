package com.ansu.analytics;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PiiMaskerTest {

    @Test
    void masksPhoneIdCardAndLongDigits() {
        assertThat(PiiMasker.maskText("我的手机13812345678，请联系")).contains("***").doesNotContain("13812345678");
        assertThat(PiiMasker.maskText("身份证11010119900307123X")).isEqualTo("身份证***");
        assertThat(PiiMasker.maskText("卡号6222021234567890123")).isEqualTo("卡号***");
    }

    @Test
    void masksRoomFormats() {
        assertThat(PiiMasker.maskText("我在314 宿舍")).doesNotContain("314").contains("***");
        assertThat(PiiMasker.maskText("3-314 跳闸了")).doesNotContain("3-314").contains("***");
    }

    @Test
    void leavesOrdinaryTextUntouched() {
        assertThat(PiiMasker.maskText("晚归怎么算？")).isEqualTo("晚归怎么算？");
        assertThat(PiiMasker.maskText("2026 年新规")).isEqualTo("2026 年新规");
        assertThat(PiiMasker.maskText(null)).isNull();
    }

    @Test
    void askerAnonymizerIsStableAndSequential() {
        PiiMasker.AskerAnonymizer anonymizer = new PiiMasker.AskerAnonymizer();
        assertThat(anonymizer.mask("314 宿舍")).isEqualTo("学生01");
        assertThat(anonymizer.mask("315 宿舍")).isEqualTo("学生02");
        assertThat(anonymizer.mask("314 宿舍")).isEqualTo("学生01");
        assertThat(anonymizer.mask(null)).isEqualTo("学生03");
    }
}