-- 正式版：启用账号密码登录，停用评委访客账号
-- 初始密码统一为 Ansu@2026，部署后请由管理员尽快修改。
UPDATE user_account
SET password_hash = '$2a$10$OrYnKEg/IUx5.bMmPQGzSeryMemp1SFGxbwXGyVvB3V6er5e/yJPG'
WHERE username IN ('student314', 'student315', 'manager01', 'admin01', 'counselor01',
                   'repair01', 'repair02', 'repair03');

UPDATE user_account
SET status = 'disabled'
WHERE role = 'guest';
