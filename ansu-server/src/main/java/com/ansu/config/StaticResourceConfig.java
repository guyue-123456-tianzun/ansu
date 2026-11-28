package com.ansu.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import com.ansu.storage.LocalStorageService;

/** 把本地上传目录映射成 /uploads/** 静态资源。 */
@Configuration
public class StaticResourceConfig implements WebMvcConfigurer {

    private final LocalStorageService storage;
    private final String prefix;

    public StaticResourceConfig(LocalStorageService storage,
                                @Value("${ansu.storage.public-prefix:/uploads}") String prefix) {
        this.storage = storage;
        this.prefix = prefix;
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String location = storage.root().toUri().toString();
        if (!location.endsWith("/")) {
            location = location + "/";
        }
        registry.addResourceHandler(prefix + "/**")
                .addResourceLocations(location)
                .setCachePeriod(3600);
    }
}
