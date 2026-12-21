package com.ansu.analytics;

import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CsvWriterTest {

    @Test
    void quotesAndEscapesRfc4180() {
        assertThat(CsvWriter.cell("a,b")).isEqualTo("\"a,b\"");
        assertThat(CsvWriter.cell("he said \"hi\"")).isEqualTo("\"he said \"\"hi\"\"\"");
        assertThat(CsvWriter.cell("正常文本")).isEqualTo("\"正常文本\"");
        assertThat(CsvWriter.cell("多行\n文本")).isEqualTo("\"多行\n文本\"");
        assertThat(CsvWriter.cell(null)).isEqualTo("\"\"");
    }

    @Test
    void prefixesFormulaInjection() {
        assertThat(CsvWriter.cell("=1+1")).isEqualTo("\"'=1+1\"");
        assertThat(CsvWriter.cell("+86")).isEqualTo("\"'+86\"");
        assertThat(CsvWriter.cell("-5")).isEqualTo("\"'-5\"");
        assertThat(CsvWriter.cell("@cmd")).isEqualTo("\"'@cmd\"");
        assertThat(CsvWriter.cell("\tindent")).isEqualTo("\"'\tindent\"");
    }

    @Test
    void joinsRowsWithCrlf() {
        assertThat(CsvWriter.row(List.of("a", "b"))).isEqualTo("\"a\",\"b\"\r\n");
        assertThat(CsvWriter.BOM).isEqualTo('\uFEFF');
    }
}