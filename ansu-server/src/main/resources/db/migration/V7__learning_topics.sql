-- 学习记录保存本次测验的知识点掌握快照，用于两次测验对比
ALTER TABLE learning_record
  ADD COLUMN topics_json JSON NULL AFTER answers_json;
