package com.ansu.regulation;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** 启动时给历史分块补向量；失败只告警，不影响关键词检索。 */
@Component
public class EmbeddingBackfill implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(EmbeddingBackfill.class);

    private final RegulationService regulationService;
    private final boolean enabled;

    public EmbeddingBackfill(RegulationService regulationService,
                             @Value("${ansu.rag.embed-backfill:true}") boolean enabled) {
        this.regulationService = regulationService;
        this.enabled = enabled;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!enabled) {
            return;
        }
        for (int round = 0; round < 5; round++) {
            RegulationService.EmbedResult result = regulationService.backfillEmbeddings(64);
            if (result.embedded() == 0) {
                if (result.pending() > 0) {
                    log.warn("仍有 {} 个分块没有向量，检索将退回关键词", result.pending());
                }
                return;
            }
            log.info("已补齐 {} 个分块向量，剩余 {}", result.embedded(), result.pending());
            if (result.pending() == 0) {
                return;
            }
        }
    }
}
