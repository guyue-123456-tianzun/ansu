package com.ansu.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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

    private static final Logger log = LoggerFactory.getLogger(StaticResourceConfig.class);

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

    /**
     * 查找前端生产包目录。依次尝试：
     * 1. 环境变量 ANSU_WEB_DIST；
     * 2. 相对后端工作目录的 ../ansu-web/dist（正常启动方式）；
     * 3. 相对 jar 所在目录的 ../ansu-web/dist（从 target 目录直接启动时）；
     * 4. classpath:/static（若把 dist 打进 jar）。
     */
    private Path resolveDist() {
        String configured = System.getenv("ANSU_WEB_DIST");
        if (configured != null && !configured.isBlank()) {
            Path custom = Paths.get(configured).toAbsolutePath().normalize();
            if (isUsable(custom)) {
                log.info("前端生产包（ANSU_WEB_DIST）：{}", custom);
                return custom;
            }
            log.warn("ANSU_WEB_DIST 指向的目录不可用：{}", custom);
        }

        Path cwd = Paths.get("").toAbsolutePath();
        Path fromCwd = cwd.resolve(Paths.get("..", "ansu-web", "dist")).normalize();
        if (isUsable(fromCwd)) {
            log.info("前端生产包（工作目录）：{}", fromCwd);
            return fromCwd;
        }

        try {
            Path jarDir = Paths.get(StaticResourceConfig.class.getProtectionDomain()
                    .getCodeSource().getLocation().toURI()).getParent();
            if (jarDir != null) {
                Path fromJar = jarDir.resolve(Paths.get("..", "ansu-web", "dist")).normalize();
                if (isUsable(fromJar)) {
                    log.info("前端生产包（jar 目录）：{}", fromJar);
                    return fromJar;
                }
            }
        } catch (Exception e) {
            log.debug("无法从 jar 位置推导前端目录", e);
        }

        log.warn("未找到前端生产包 dist，8080 只提供 /api/**。"
                + "请确认 ansu-web/dist 存在，或改用 scripts\\start-ansu.ps1 启动。当前工作目录：{}", cwd);
        return null;
    }

    private static boolean isUsable(Path dir) {
        return Files.isDirectory(dir) && Files.exists(dir.resolve("index.html"));
    }
}
