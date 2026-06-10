-- 总后台管理员表
CREATE TABLE IF NOT EXISTS super_admin (
    id          BIGINT PRIMARY KEY AUTO_INCREMENT,
    username    VARCHAR(50) NOT NULL,
    password    VARCHAR(255) NOT NULL,
    nickname    VARCHAR(50) COMMENT '昵称',
    role        VARCHAR(20) DEFAULT 'super_admin' COMMENT 'super_admin/readonly',
    status      TINYINT DEFAULT 1,
    created_at  DATETIME DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_username (username)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 插入默认超级管理员 (密码: super123)
INSERT INTO super_admin (username, password, nickname) VALUES
('superadmin', '$2a$10$N.zmdr9k7uOCQb376NoUnuTJ8iAt6Z5EHsM8lE9lBOsl7iKTVKIUi', '超级管理员');
