# 检索向量化：本地 bge-small-zh + 混合打分

> 目标：解决关键词检索的同义词召回问题（问「跳闸」召回不到「分闸/恢复」），同时不牺牲精确匹配。
> 实现日期：2026-11-27。

## 1. 为什么用本地模型

先试了智谱 `embedding-3`（2048 维）：效果可接受，但**单次 3.4–3.7 秒**，每次检索/问答都要多等 3 秒，交互上不可接受。

改用 `fastembed` + `BAAI/bge-small-zh-v1.5`（ONNX，512 维）：

| 指标 | embedding-3（API） | bge-small-zh（本地） |
|---|---|---|
| 单条耗时 | 3.4s | **77ms**（首次加载模型 0.9s） |
| 维度 | 2048 | 512 |
| 依赖 | 网络 + Key | 一次下载 ~95MB，之后离线 |
| 成本 | 按 token 计费 | 0 |

## 2. 落库

- `V4__chunk_embedding.sql`：`regulation_chunk` 增加 `embedding_json MEDIUMTEXT`（已有 `embedding_model` 列）。
- 上传/重建索引时，分块入库后按 16 条一批调 `/ai/embed`，把向量写回（保留 5 位小数）。
- `EmbeddingBackfill`（ApplicationRunner）启动时补齐 `embedding_json IS NULL` 的历史分块，最多 5 轮；失败只告警，检索自动退回关键词。
- `V5__reset_chunk_embedding.sql`：切换模型时清空旧向量（2048 维不能和 512 维混用），由 backfill 重新生成。

## 3. 混合打分

```text
keyword = Σ(1 + log(N/(df+1))) × 6 + min(词频, 10) + 全词命中 4     # 原 IDF 打分
vector  = cosine(查询向量, 分块向量)                                 # 0–1
score   = (0.65 × vector + 0.35 × keyword / maxKeyword) × 100      # 有向量时
score   = keyword                                                  # 无向量时
```

- 65% 语义 + 35% 关键词：语义负责同义词召回，关键词保证「热得快」这种专有词不被稀释。
- 任一分块没有向量（或 embedding 服务不可用）→ 整体退回纯关键词，接口 `retrieval` 字段标明 `hybrid` / `keyword`。

## 4. 效果

「跳闸了怎么办？」（规定原文里没有「跳闸」二字）：

| | 关键词检索 | 混合检索 |
|---|---|---|
| Top1 | 文档标题块（无意义） | 第十条（分闸、5 秒撤除） |
| 问答结果 | 兜底模板 | 「跳闸后应撤除违规设备，系统将在 30 秒后自动恢复供电……依据第十一条」 |
| 检索耗时 | 0.1s | **0.36s**（本地嵌入 77ms + 暴力余弦） |

「热得快算违规吗？」仍然稳定命中第四条（score 71.3，vec 0.559 + 关键词 3 项全覆盖），说明混合没有牺牲精确匹配。

问答端到端从 5.2s 降到 **2.1s**（少了 API 嵌入的 3 秒）。

截图：`docs/ui/screenshots-p3/ai-qa/02-vector-qa.png`。

## 5. 代码位置

| 文件 | 作用 |
|---|---|
| `ansu-ai/app/routers/embed.py` | 本地模型懒加载、批量向量、健康检查 |
| `AiClient.embed()` | Java 调侧车，30s 超时，失败返回 empty |
| `RegulationService` | 入库嵌入、启动补向量、混合打分、`retrieval` 标记 |
| `EmbeddingBackfill` | 启动补齐历史分块 |
| `V4/V5` 迁移 | 向量列、旧向量清理 |

## 6. 已知边界

- 19 个分块时暴力遍历足够；上千块需要向量索引（Chroma/pgvector），当前每次请求会把所有分块向量从 JSON 解析一遍。
- 512 维小模型对「跳闸 vs 分闸」这类近义有效，但更细的语义（处罚尺度、流程顺序）仍可能排不准。
- 没有 rerank 与查询改写；问「被发现了会怎么处理」仍可能只答「按违规处理」，因为 Top5 里没有处置条款。
- 模型首次加载 0.9s（已缓存），进程重启后第一次检索会慢一点。
- 向量存在 MySQL 文本列，单块 512×~8 字符 ≈ 5KB，适合演示，不适合大规模。
