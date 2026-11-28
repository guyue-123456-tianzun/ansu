# 报修图片上传（本地存储 + StorageService）

> 实现日期：2026-11-28。表里早有 `photo_url`，这次把上传、校验、静态访问和两端展示补齐。

## 1. 存储抽象

```java
public interface StorageService {
    String store(InputStream in, String originalName, String contentType, String category);
    Resource load(String publicPath);
    void delete(String publicPath);
}
```

`LocalStorageService`（当前实现）：

```text
data/uploads/{category}/{yyyyMM}/{uuid}.{ext}
→ 对外路径 /uploads/repairs/202611/8f3ba46b….png
```

- 扩展名白名单 `jpg/jpeg/png/webp`，文件名用 UUID，避免中文与重名；
- 路径规范化后必须落在根目录内，防目录穿越；
- 根目录可配：`STORAGE_ROOT`（默认 `./data/uploads`），对外前缀 `ansu.storage.public-prefix`。
- 以后换对象存储：新增一个 `OssStorage implements StorageService` 即可，业务代码不动。

`StaticResourceConfig` 把 `/uploads/**` 映射到磁盘目录；`SecurityConfig` 放行 `GET /uploads/**`（上传仍需登录）。

## 2. 接口

```http
POST /api/student/repairs/{id}/photo      # multipart/form-data, file=<图片>
Authorization: Bearer <student>
```

- 只能给**本宿舍**的工单补图；
- 仅 `open` / `accepted` 状态可传，处理中及之后返回 409；
- ≤5MB，类型必须是 `image/jpeg|png|webp`；
- 重传会删除旧文件，只保留一张图；
- 创建工单时如果直接带 `photoUrl`，只接受 `/uploads/` 前缀（防止塞外链）。

## 3. 前端

- 学生端 `/m/repairs`：表单里「＋ 添加照片（可选）」，本地预览、可移除；提交时先建单再上传，上传失败只提示、不影响工单；
- 工单卡片对 `open/accepted` 状态提供「补充照片 / 更换照片」，同样走补图接口；
- 工单列表显示照片，点击新窗口看原图；
- 管理端 `/admin/repairs`：描述前显示 28px 缩略图，点击查看；
- Vite 的 `server.proxy` 与 `preview.proxy` 都补了 `/uploads`，否则预览环境图片 404。

## 4. 验证

| 用例 | 结果 |
|---|---|
| 上传 39KB PNG | 200，返回 `/uploads/repairs/202611/….png` |
| 直接访问该路径 | 200，`image/png`，字节数一致 |
| 上传 `text/plain` | 400「只支持 jpg / png / webp」 |
| 重传同一工单 | 新文件生成，旧文件被删除（目录只剩 1 个文件） |
| 管理端列表 | 补上 `photo_url` 字段后缩略图正常（此前 SQL 漏选，列表为 null） |

截图：`docs/ui/screenshots-p3/repair-photo/01-student-repair-photo.png`、`02-admin-repair-thumb.png`。

## 5. 已知边界

- 文件是**公开可读**的：路径带 UUID 不好猜，但拿到链接的人都能看；真要鉴权得走签名 URL 或经后端代理。
- 单机本地盘：多实例部署不共享，换机器要连同 `data/uploads` 一起迁移。
- 没有压缩、没有 EXIF 清理；手机原图可能几 MB，演示够用。
- 一个工单只能一张图；多图需要新表 `repair_photo`。
- 派单仍是人工接单，没有按类别/负载自动分配。
