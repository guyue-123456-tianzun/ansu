-- 为每间宿舍补齐学生身份，登录页可选择全部宿舍
INSERT INTO user_account (school_id, username, role, display_name, dorm_id, status)
SELECT 1, CONCAT('student', d.room_no), 'student', CONCAT(d.room_no, ' 宿舍'), d.id, 'active'
FROM dorm d
WHERE NOT EXISTS (
    SELECT 1 FROM user_account u WHERE u.username = CONCAT('student', d.room_no)
);
