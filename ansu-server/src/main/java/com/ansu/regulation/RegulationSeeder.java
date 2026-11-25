package com.ansu.regulation;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** 演示/空库时自动导入一份内置规定，保证检索一进来就有内容。 */
@Component
public class RegulationSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(RegulationSeeder.class);

    private final RegulationService regulationService;
    private final boolean seed;

    public RegulationSeeder(RegulationService regulationService,
                            @Value("${ansu.regulation.seed:true}") boolean seed) {
        this.regulationService = regulationService;
        this.seed = seed;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!seed) {
            return;
        }
        int chunks = regulationService.importSampleIfEmpty();
        if (chunks > 0) {
            log.info("已导入内置样例规定，分块 {} 个", chunks);
        }
    }
}
