package com.ansu.storage;

import java.io.IOException;
import java.io.InputStream;

import org.springframework.core.io.Resource;

/** 文件存储抽象：当前本地实现，后续可替换为对象存储而不改业务代码。 */
public interface StorageService {

    /**
     * 保存文件并返回可访问的相对路径（如 /uploads/repairs/202611/xxx.jpg）。
     */
    String store(InputStream input, String originalName, String contentType, String category) throws IOException;

    /** 读取文件；路径非法或不存在返回 null。 */
    Resource load(String publicPath);

    /** 删除文件；不存在时静默。 */
    void delete(String publicPath);
}
