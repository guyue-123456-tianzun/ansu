-- P3-3 向量检索：分块向量落在 regulation_chunk，供混合打分使用
ALTER TABLE regulation_chunk
  ADD COLUMN embedding_json MEDIUMTEXT NULL AFTER token_count;
