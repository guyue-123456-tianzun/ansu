package com.ansu.storage;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;

import com.ansu.common.TimeUtil;

/**
 * 本地磁盘存储：data/uploads/{category}/{yyyyMM}/{uuid}.{ext}
 * 只接受图片扩展名，文件名随机，避免中文与重名。
 */
@Service
public class LocalStorageService implements StorageService {

    private static final Logger log = LoggerFactory.getLogger(LocalStorageService.class);
    private static final Set<String> ALLOWED_EXT = Set.of("jpg", "jpeg", "png", "webp");
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("yyyyMM");

    private final Path root;
    private final String publicPrefix;

    public LocalStorageService(
            @Value("${ansu.storage.root:./data/uploads}") String root,
            @Value("${ansu.storage.public-prefix:/uploads}") String publicPrefix) {
        this.root = Paths.get(root).toAbsolutePath().normalize();
        this.publicPrefix = publicPrefix.endsWith("/")
                ? publicPrefix.substring(0, publicPrefix.length() - 1)
                : publicPrefix;
    }

    public Path root() {
        return root;
    }

    @Override
    public String store(InputStream input, String originalName, String contentType, String category) throws IOException {
        String ext = extension(originalName);
        if (!ALLOWED_EXT.contains(ext)) {
            throw new IllegalArgumentException("只支持 jpg / png / webp 图片");
        }
        String safeCategory = category == null || category.isBlank() ? "misc" : category.replaceAll("[^a-z]", "");
        String month = LocalDate.now(TimeUtil.ZONE).format(MONTH);
        Path dir = root.resolve(safeCategory).resolve(month);
        Files.createDirectories(dir);

        String name = UUID.randomUUID().toString().replace("-", "") + "." + ext;
        Path target = dir.resolve(name);
        Files.copy(input, target, StandardCopyOption.REPLACE_EXISTING);
        String publicPath = publicPrefix + "/" + safeCategory + "/" + month + "/" + name;
        log.info("文件已保存 {} ({} bytes, {})", publicPath, Files.size(target), contentType);
        return publicPath;
    }

    @Override
    public Resource load(String publicPath) {
        Path path = resolve(publicPath);
        if (path == null || !Files.isRegularFile(path)) {
            return null;
        }
        return new FileSystemResource(path);
    }

    @Override
    public void delete(String publicPath) {
        Path path = resolve(publicPath);
        if (path == null) {
            return;
        }
        try {
            Files.deleteIfExists(path);
        } catch (IOException e) {
            log.warn("删除文件失败 {}：{}", publicPath, e.getMessage());
        }
    }

    /** 只允许 publicPrefix 下的路径，且规范化后不能逃出根目录。 */
    private Path resolve(String publicPath) {
        if (publicPath == null || !publicPath.startsWith(publicPrefix + "/")) {
            return null;
        }
        String relative = publicPath.substring(publicPrefix.length() + 1);
        Path path = root.resolve(relative).normalize();
        if (!path.startsWith(root)) {
            return null;
        }
        return path;
    }

    private static String extension(String name) {
        if (name == null) {
            return "";
        }
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }
}
