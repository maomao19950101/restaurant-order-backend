-- 餐厅扫码订餐系统 - 数据库初始化

SET NAMES utf8mb4;
SET CHARACTER SET utf8mb4;

USE restaurant;

-- 餐厅
CREATE TABLE IF NOT EXISTS restaurant (
    id          BIGINT PRIMARY KEY AUTO_INCREMENT,
    name        VARCHAR(100) NOT NULL COMMENT '餐厅名称',
    address     VARCHAR(255) COMMENT '地址',
    phone       VARCHAR(20) COMMENT '联系电话',
    logo        VARCHAR(255) COMMENT 'Logo URL',
    business_hours VARCHAR(100) COMMENT '营业时间',
    status      TINYINT DEFAULT 1 COMMENT '1营业 0歇业',
    created_at  DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at  DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 桌台
CREATE TABLE IF NOT EXISTS dining_table (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    restaurant_id   BIGINT NOT NULL,
    table_no        VARCHAR(20) NOT NULL COMMENT '桌号',
    seats           INT DEFAULT 4 COMMENT '座位数',
    status          TINYINT DEFAULT 0 COMMENT '0空闲 1用餐中 2待清理',
    created_at      DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_restaurant_no (restaurant_id, table_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 菜品分类
CREATE TABLE IF NOT EXISTS category (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    restaurant_id   BIGINT NOT NULL,
    name            VARCHAR(50) NOT NULL COMMENT '分类名称',
    icon            VARCHAR(255) COMMENT '图标',
    sort_order      INT DEFAULT 0 COMMENT '排序',
    status          TINYINT DEFAULT 1 COMMENT '1启用 0禁用',
    created_at      DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_restaurant (restaurant_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 菜品
CREATE TABLE IF NOT EXISTS dish (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    restaurant_id   BIGINT NOT NULL,
    category_id     BIGINT NOT NULL,
    name            VARCHAR(100) NOT NULL COMMENT '菜品名称',
    description     TEXT COMMENT '描述',
    price           DECIMAL(10,2) NOT NULL COMMENT '价格',
    image           VARCHAR(255) COMMENT '图片URL',
    status          TINYINT DEFAULT 1 COMMENT '1上架 0下架',
    stock           INT DEFAULT -1 COMMENT '库存，-1不限',
    sales           INT DEFAULT 0 COMMENT '销量',
    sort_order      INT DEFAULT 0,
    created_at      DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_restaurant (restaurant_id),
    INDEX idx_category (category_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 菜品规格
CREATE TABLE IF NOT EXISTS dish_spec (
    id          BIGINT PRIMARY KEY AUTO_INCREMENT,
    dish_id     BIGINT NOT NULL,
    group_name  VARCHAR(50) NOT NULL COMMENT '规格组名，如"份量""辣度"',
    value       VARCHAR(50) NOT NULL COMMENT '规格值，如"大份""微辣"',
    price_diff  DECIMAL(10,2) DEFAULT 0 COMMENT '加价',
    sort_order  INT DEFAULT 0,
    INDEX idx_dish (dish_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 订单
CREATE TABLE IF NOT EXISTS `order` (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    order_no        VARCHAR(32) NOT NULL UNIQUE COMMENT '订单编号',
    restaurant_id   BIGINT NOT NULL,
    table_id        BIGINT NOT NULL,
    openid          VARCHAR(64) NOT NULL COMMENT '微信openid',
    total_amount    DECIMAL(10,2) NOT NULL COMMENT '总金额',
    status          TINYINT DEFAULT 0 COMMENT '0待接单 1已接单 2制作中 3已出餐 4已完成 5已取消',
    remark          VARCHAR(255) COMMENT '备注',
    paid            TINYINT DEFAULT 0 COMMENT '0未付 1已付',
    item_count      INT DEFAULT 0 COMMENT '菜品总数',
    created_at      DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_restaurant_status (restaurant_id, status),
    INDEX idx_table (table_id),
    INDEX idx_openid (openid),
    INDEX idx_created (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 订单明细
CREATE TABLE IF NOT EXISTS order_item (
    id          BIGINT PRIMARY KEY AUTO_INCREMENT,
    order_id    BIGINT NOT NULL,
    dish_id     BIGINT NOT NULL,
    dish_name   VARCHAR(100) NOT NULL COMMENT '菜品名称快照',
    dish_image  VARCHAR(255) COMMENT '图片快照',
    spec        VARCHAR(100) COMMENT '规格描述',
    price       DECIMAL(10,2) NOT NULL COMMENT '单价',
    quantity    INT NOT NULL DEFAULT 1,
    subtotal    DECIMAL(10,2) NOT NULL COMMENT '小计',
    remark      VARCHAR(255) COMMENT '备注',
    status      TINYINT DEFAULT 0 COMMENT '0待做 1制作中 2已出餐',
    INDEX idx_order (order_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 支付记录
CREATE TABLE IF NOT EXISTS payment (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    order_id        BIGINT NOT NULL,
    amount          DECIMAL(10,2) NOT NULL,
    payment_method  VARCHAR(20) DEFAULT 'wechat',
    transaction_id  VARCHAR(64) COMMENT '微信支付单号',
    status          TINYINT DEFAULT 0 COMMENT '0待支付 1已支付 2已退款',
    paid_at         DATETIME,
    created_at      DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_order (order_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 管理员用户
CREATE TABLE IF NOT EXISTS admin_user (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    restaurant_id   BIGINT NOT NULL,
    username        VARCHAR(50) NOT NULL,
    password        VARCHAR(255) NOT NULL,
    role            VARCHAR(20) DEFAULT 'admin' COMMENT 'admin/manager/kitchen',
    status          TINYINT DEFAULT 1,
    created_at      DATETIME DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_username (username)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 插入默认数据
INSERT INTO restaurant (name, address, phone, business_hours) VALUES
('示例餐厅', '上海市浦东新区XX路XX号', '021-12345678', '10:00-22:00');

INSERT INTO category (restaurant_id, name, sort_order) VALUES
(1, '推荐', 1),
(1, '热菜', 2),
(1, '凉菜', 3),
(1, '汤类', 4),
(1, '主食', 5),
(1, '饮品', 6);

INSERT INTO dish (restaurant_id, category_id, name, description, price, sort_order) VALUES
(1, 1, '宫保鸡丁', '经典川菜，鸡胸肉配花生米', 38.00, 1),
(1, 1, '红烧肉', '五花肉慢炖，肥而不腻', 48.00, 2),
(1, 2, '麻婆豆腐', '麻辣鲜香，下饭神器', 28.00, 1),
(1, 2, '鱼香肉丝', '酸甜微辣，经典家常', 32.00, 2),
(1, 3, '凉拌黄瓜', '清脆爽口', 12.00, 1),
(1, 3, '皮蛋豆腐', '开胃凉菜', 16.00, 2),
(1, 4, '番茄蛋汤', '家常汤品', 15.00, 1),
(1, 4, '紫菜蛋花汤', '清淡可口', 12.00, 2),
(1, 5, '米饭', '东北大米', 3.00, 1),
(1, 5, '炒饭', '蛋炒饭', 18.00, 2),
(1, 6, '可乐', '冰镇可口可乐', 5.00, 1),
(1, 6, '柠檬水', '鲜榨柠檬水', 8.00, 2);

INSERT INTO dish_spec (dish_id, group_name, value, price_diff) VALUES
(1, '份量', '小份', 0.00),
(1, '份量', '大份', 10.00),
(3, '辣度', '微辣', 0.00),
(3, '辣度', '中辣', 0.00),
(3, '辣度', '特辣', 2.00),
(9, '份量', '小碗', 0.00),
(9, '份量', '大碗', 2.00);

INSERT INTO dining_table (restaurant_id, table_no, seats) VALUES
(1, 'A1', 2),
(1, 'A2', 2),
(1, 'A3', 4),
(1, 'A4', 4),
(1, 'B1', 6),
(1, 'B2', 6),
(1, 'C1', 8),
(1, 'C2', 10);

INSERT INTO admin_user (restaurant_id, username, password, role) VALUES
(1, 'admin', '$2a$10$N.zmdr9k7uOCQb376NoUnuTJ8iAt6Z5EHsM8lE9lBOsl7iKTVKIUi', 'admin');
-- 默认密码: admin123
