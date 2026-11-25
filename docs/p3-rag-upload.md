# P3-1 · 规定上传、解析分块与检索

> 规格来源：`06-RAG学习模块详细设计` §「本地上传规定 → 解析分块 → 检索」；表 `regulation_document` / `regulation_chunk` / `ingestion_job`（V1 已建，无需迁移）。
> 实现日期：2026-11-25。本轮只做「入库 + 可检索」，向量化、出题、审核留到 P3-2。

## 1. 能力

| 能力 | 说明 |
|---|---|
| 上传 | pdf / docx / txt / md，≤ 30MB，SHA-256 去重（重复返回 409） |
| 解析 | PDFBox 抽 PDF（保留分页）、POI 抽 DOCX（段落 + 表格）、TXT/MD 直读（UTF-8 失败退 GB18030） |
| 分块 | 识别「第 X 章 / 第 X 条」，目标 600 字、硬上限 900、过短并入下一块；长段按句切 |
| 标号 | 块的 `article_no` 取块内**第一条**；检索结果按命中位置回填最近一条 |
| 检索 | 中文 bigram + 英文单词；覆盖率 × 10 + 词频（封顶 12）+ 全词命中 6 分 |
| 生命周期 | `parsing → ready`，失败记 `failed + error_message`；可重建索引、归档 |
| 种子 | 空库启动时自动导入内置样例《学生宿舍用电安全管理规定》 |

## 2. 接口

```http
POST /api/admin/regulations            # multipart: file, title?, category?, version?, effectiveFrom?
GET  /api/admin/regulations            # 列表（不含已归档）
GET  /api/admin/regulations/{id}?chunkLimit=30
POST /api/admin/regulations/{id}/reindex
DELETE /api/admin/regulations/{id}     # 归档（软删）
GET  /api/admin/regulations/search?q=热得快&limit=8&documentId=
```

检索返回：

```json
{
  "query": "热得快", "terms": ["热得", "得快"], "total": 2,
  "items": [{
    "document_id": 1, "document_title": "学生宿舍用电安全管理规定（样例）",
    "chunk_no": 4, "article_no": "第四条", "chapter": "第二章 用电行为规范", "page_no": 1,
    "score": 28.0, "coverage": 2,
    "snippet": "…第四条 宿舍内禁止使用热得快、电炉、电热锅…"
  }]
}
```

权限：仅 `manager` / `admin`；学生端不可见。

## 3. 代码

| 文件 | 作用 |
|---|---|
| `regulation/TextExtractor.java` | PDF / DOCX / TXT / MD 抽文本，PDF 保留 `\f` 分页 |
| `regulation/Chunker.java` | 章节识别、定长切块、条号/页码标注 |
| `regulation/TextTokenizer.java` | 中英混排分词（bigram）与词频 |
| `regulation/RegulationService.java` | 上传、索引、检索、归档、种子导入 |
| `regulation/RegulationController.java` | 六个端点 |
| `regulation/RegulationSeeder.java` | 空库导入样例 |
| `views/admin/RegulationView.vue` | 规定库页面 |
| `resources/regulations/sample-dorm-electricity.md` | 内置样例（5 章 20 条） |

存储：`data/regulations/{uuid}.{ext}`（`data/` 已在 .gitignore）；路径可通过 `REGULATION_DIR` 覆盖。

## 4. 修过的两个分块 bug

1. **每个块都带着文档开头**：`flush()` 没清空 `StringBuilder`，章节/条号分支落盘后缓冲未清，后续内容不断累积，24 个块全部重复前缀。改为 `flush()` 内部清空后，样例降到 13 个干净块。
2. **条号挂错**：块在「第二条」标题处落盘，块内主要是第一条内容，却标成第二条。改为块内首条优先；检索结果再按命中位置回填最近条号（PDF 那篇的「热得快」从第一条纠正为第二条）。

## 5. 验证

单元测试 4 条（`RegulationChunkerTest`）：

```
splitsByArticleAndLabelsWithFirstArticle   条号取块内首条
keepsPageNumbersAcrossPageBreaks           跨页块带页码且不为空
splittersLongParagraphIntoReadableChunks   长段切分后每块 ≤ 1200 字
extractsTextFromDocx                       POI 建 docx → 抽文本 → 分块
```

接口手测：

| 用例 | 结果 |
|---|---|
| 空库启动 | 自动导入样例，13 块，状态 ready |
| 上传 TXT | doc id=2，1 块，ready |
| 重复上传同一文件 | 409「该文件已上传过」 |
| 上传 PDF（Edge 打印的 2 页） | 2 页、5 块，第 1/2 页页码正确 |
| 检索「热得快」 | 命中 2 条，样例第四条 28 分、研究生公寓第二条 28 分 |
| 检索「500mA」 | 命中 2 条（样例第十二条、研究生公寓第五条） |
| 检索「2000W」 | 命中 3 条，跨两篇文档 |
| 归档文档 | 列表消失，检索不再命中 |
| 重建索引 | 13 块 → 13 块，条号/页码正确 |

界面（1440×960）：`docs/ui/screenshots-p3/01-regulations.png`、`02-search.png`、`03-locate.png`；`scrollHeight=960`，无横向溢出。

## 6. 已知边界

- **扫描件 PDF 不 OCR**：纯图片 PDF 抽不出文字，会以「没有解析出文本内容」失败，需在 P3-2 接 OCR。
- **关键词检索不是向量检索**：同义词（热得快 / 电热棒）召回不到；接 embedding 后再替换 `search()` 的打分部分。
- **上传同步解析**：大文件会占用请求线程；P3-2 改成 `ingestion_job` 异步消费。
- **docx 只过了单测**：没有真实学校文档样本，段落/表格之外的文本框、页眉页脚不抽。
- 检索一次最多返回 30 条，单文档详情最多返回 500 块。
