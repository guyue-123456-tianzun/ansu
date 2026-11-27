-- 向量模型从 embedding-3（2048 维）切换为本地 bge-small-zh（512 维），旧向量作废
UPDATE regulation_chunk
SET embedding_json = NULL, embedding_model = NULL
WHERE embedding_model IS NULL OR embedding_model <> 'bge-small-zh-v1.5';
