package com.ansu.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

import com.ansu.storage.LocalStorageService;

/**
 * 静态资源：
 * 1. 把本地上传目录映射成 /uploads/**；
 * 2. 如果存在 ansu-web/dist，则托管前端生产包，并对前端路由回退到 index.html。
 */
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

        Path dist = resolveDist();
        if (dist == null) {
            return;
        }
        String distLocation = dist.toUri().toString();
        if (!distLocation.endsWith("/")) {
            distLocation = distLocation + "/";
        }
        registry.addResourceHandler("/**")
                .addResourceLocations(distLocation)
                .resourceChain(true)
                .addResolver(new PathResourceResolver() {
                    @Override
                    protected Resource getResource(String resourcePath, Resource location) throws IOException {
                        String path = resourcePath.startsWith("/") ? resourcePath.substring(1) : resourcePath;
                        if (path.startsWith("api/") || path.startsWith("uploads/")) {
                            return null;
                        }
                        Resource requested = location.createRelative(path);
                        if (requested.exists() && requested.isReadable()) {
                            return requested;
                        }
                        Resource index = location.createRelative("index.html");
                        return index.exists() ? index : null;
                    }
                });
    }

    /** dist 目录可用 ANSU_WEB_DIST 覆盖；默认相对后端工作目录的 ../ansu-web/dist。 */
    private Path resolveDist() {
        String configured = System.getenv("ANSU_WEB_DIST");
        Path dist;
        if (configured != null && !configured.isBlank()) {
            dist = Paths.get(configured);
        } else {
            dist = Paths.get("..", "ansu-web", "dist");
        }
        dist = dist.toAbsolutePath().normalize();
        if (Files.isDirectory(dist) && Files.exists(dist.resolve("index.html"))) {
            return dist;
        }
        return null;
    }
}
