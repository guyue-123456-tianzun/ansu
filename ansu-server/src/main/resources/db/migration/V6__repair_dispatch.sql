-- 自动派单：给维修人员加技能标签，并补两个维修账号用于负载均衡演示
ALTER TABLE user_account
  ADD COLUMN skills VARCHAR(64) NULL AFTER status;

UPDATE user_account SET skills = 'socket,trip,heat,other' WHERE username = 'repair01';

INSERT INTO user_account (school_id, username, password_hash, role, display_name, status, skills)
VALUES
  (1, 'repair02', NULL, 'repair', '维修 02', 'active', 'socket,trip'),
  (1, 'repair03', NULL, 'repair', '维修 03', 'active', 'heat,other');
