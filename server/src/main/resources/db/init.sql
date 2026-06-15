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
    latitude    DECIMAL(10,7) DEFAULT NULL COMMENT '纬度',
    longitude   DECIMAL(10,7) DEFAULT NULL COMMENT '经度',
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
    id          BIGINT PRIMARY KEY AUTO_INCREMENT,
    restaurant_id BIGINT NOT NULL,
    category_id BIGINT NOT NULL,
    name        VARCHAR(100) NOT NULL COMMENT '菜品名称',
    description TEXT COMMENT '描述',
    price       DECIMAL(10,2) NOT NULL COMMENT '价格',
    peak_price  DECIMAL(10,2) DEFAULT NULL COMMENT '高峰价格',
    off_peak_price DECIMAL(10,2) DEFAULT NULL COMMENT '低谷价格',
    peak_hours  VARCHAR(100) DEFAULT NULL COMMENT '高峰时段 如 11:00-13:00,17:00-19:00',
    cost_price  DECIMAL(10,2) DEFAULT NULL COMMENT '成本价',
    image       VARCHAR(255) COMMENT '图片URL',
    status      TINYINT DEFAULT 1 COMMENT '1上架 0下架',
    stock       INT DEFAULT -1 COMMENT '库存 -1不限',
    sales       INT DEFAULT 0 COMMENT '销量',
    sort_order  INT DEFAULT 0,
    created_at  DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at  DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_restaurant_category (restaurant_id, category_id)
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
    table_id        BIGINT DEFAULT NULL COMMENT '堂食桌台ID',
    order_type      TINYINT DEFAULT 1 COMMENT '1=堂食 2=自取 3=外卖',
    address_id      BIGINT DEFAULT NULL COMMENT '外卖地址ID',
    delivery_fee    DECIMAL(10,2) DEFAULT 0.00 COMMENT '配送费',
    pickup_code     VARCHAR(10) DEFAULT NULL COMMENT '自取码',
    openid          VARCHAR(64) NOT NULL COMMENT '微信openid',
    total_amount    DECIMAL(10,2) NOT NULL COMMENT '总金额',
    status          TINYINT DEFAULT 0 COMMENT '-1待支付 0待接单 1已接单 2制作中 3已出餐 4已完成 5已取消',
    remark          VARCHAR(255) COMMENT '备注',
    paid            TINYINT DEFAULT 0 COMMENT '0未付 1已付',
    item_count      INT DEFAULT 0 COMMENT '菜品总数',
    created_at      DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_restaurant_status (restaurant_id, status),
    INDEX idx_table (table_id),
    INDEX idx_openid (openid),
    INDEX idx_order_type (order_type),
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
    transaction_id  VARCHAR(64) COMMENT '支付单号',
    currency        VARCHAR(10) DEFAULT 'CNY' COMMENT 'CNY/HKD',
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

-- 微信用户表
CREATE TABLE IF NOT EXISTS wechat_user (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    openid        VARCHAR(64) NOT NULL UNIQUE,
    unionid       VARCHAR(64) DEFAULT NULL,
    nickname      VARCHAR(64) DEFAULT '',
    avatar        VARCHAR(512) DEFAULT '',
    phone         VARCHAR(20) DEFAULT NULL,
    member_level  INT DEFAULT 1,
    points        INT DEFAULT 0,
    total_points  INT DEFAULT 0,
    created_at    DATETIME DEFAULT CURRENT_TIMESTAMP,
    last_login_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_openid (openid)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 配送地址表
CREATE TABLE IF NOT EXISTS delivery_address (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id     BIGINT NOT NULL,
    openid      VARCHAR(64) NOT NULL,
    name        VARCHAR(32) NOT NULL COMMENT '联系人姓名',
    phone       VARCHAR(20) NOT NULL COMMENT '联系电话',
    province    VARCHAR(32) DEFAULT '',
    city        VARCHAR(32) DEFAULT '',
    district    VARCHAR(32) DEFAULT '',
    detail      VARCHAR(255) NOT NULL COMMENT '详细地址',
    latitude    DECIMAL(10,7) DEFAULT NULL,
    longitude   DECIMAL(10,7) DEFAULT NULL,
    is_default  TINYINT DEFAULT 0,
    created_at  DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at  DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_user_id (user_id),
    INDEX idx_openid (openid)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 打印机配置表
CREATE TABLE IF NOT EXISTS printer (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    restaurant_id   BIGINT NOT NULL,
    name            VARCHAR(64) NOT NULL COMMENT '打印机名称',
    type            VARCHAR(32) DEFAULT 'thermal' COMMENT 'thermal=热敏 laser=激光',
    connection_type VARCHAR(32) DEFAULT 'network' COMMENT 'network=网络 usb=USB bluetooth=蓝牙',
    connection_config VARCHAR(255) DEFAULT '' COMMENT '连接配置(IP端口路径)',
    categories      VARCHAR(255) DEFAULT '' COMMENT '负责的分类ID逗号分隔空=全部',
    is_default      TINYINT DEFAULT 0 COMMENT '是否默认打印机',
    status          TINYINT DEFAULT 1 COMMENT '1启用 0禁用',
    created_at      DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_restaurant (restaurant_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 评价表
CREATE TABLE IF NOT EXISTS review (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    restaurant_id   BIGINT NOT NULL,
    order_id        BIGINT,
    order_no        VARCHAR(32),
    openid          VARCHAR(64) NOT NULL,
    nickname        VARCHAR(64) DEFAULT '',
    avatar          VARCHAR(512) DEFAULT '',
    rating          INT NOT NULL COMMENT '1-5星',
    tags            VARCHAR(255) DEFAULT '',
    content         TEXT,
    images          TEXT COMMENT '图片URL逗号分隔',
    is_anonymous    TINYINT DEFAULT 0,
    reply           TEXT,
    reply_time      DATETIME,
    status          TINYINT DEFAULT 1 COMMENT '1显示 0隐藏',
    created_at      DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_restaurant (restaurant_id),
    INDEX idx_order (order_no),
    INDEX idx_openid (openid)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 套餐表
CREATE TABLE IF NOT EXISTS combo (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    restaurant_id   BIGINT NOT NULL,
    name            VARCHAR(100) NOT NULL,
    description     TEXT,
    image           VARCHAR(255),
    original_price  DECIMAL(10,2),
    combo_price     DECIMAL(10,2),
    status          TINYINT DEFAULT 1,
    created_at      DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_restaurant (restaurant_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 套餐明细表
CREATE TABLE IF NOT EXISTS combo_item (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    combo_id        BIGINT NOT NULL,
    dish_id         BIGINT NOT NULL,
    quantity        INT DEFAULT 1,
    INDEX idx_combo (combo_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 小票模板表
CREATE TABLE IF NOT EXISTS receipt_template (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    restaurant_id   BIGINT NOT NULL,
    name            VARCHAR(64) NOT NULL,
    content         TEXT NOT NULL,
    is_default      TINYINT DEFAULT 0,
    created_at      DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_restaurant (restaurant_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 优惠券表
CREATE TABLE IF NOT EXISTS coupon (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    restaurant_id   BIGINT NOT NULL,
    name            VARCHAR(100) NOT NULL,
    type            VARCHAR(20) DEFAULT 'fixed' COMMENT 'fixed=满减 discount=折扣 free=免单',
    value           DECIMAL(10,2) NOT NULL COMMENT '优惠值(金额或折扣)',
    min_amount      DECIMAL(10,2) DEFAULT 0 COMMENT '最低消费',
    total_count     INT DEFAULT 0 COMMENT '总发放量',
    used_count      INT DEFAULT 0 COMMENT '已领取数',
    start_time      DATETIME,
    end_time        DATETIME,
    status          TINYINT DEFAULT 1,
    created_at      DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_restaurant (restaurant_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 用户优惠券表
CREATE TABLE IF NOT EXISTS user_coupon (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    coupon_id       BIGINT NOT NULL,
    user_id         BIGINT,
    openid          VARCHAR(64) NOT NULL,
    status          TINYINT DEFAULT 0 COMMENT '0未使用 1已使用 2已过期',
    used_at         DATETIME,
    created_at      DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_openid (openid),
    INDEX idx_coupon (coupon_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 积分记录表
CREATE TABLE IF NOT EXISTS points_record (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id         BIGINT,
    openid          VARCHAR(64) NOT NULL,
    restaurant_id   BIGINT,
    points          INT NOT NULL COMMENT '正=获得 负=消费',
    type            VARCHAR(32) COMMENT 'order=下单 review=评价 sign=签到 exchange=兑换',
    description     VARCHAR(255),
    order_id        BIGINT,
    created_at      DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_openid (openid)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 会员等级表
CREATE TABLE IF NOT EXISTS member_level (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    restaurant_id   BIGINT NOT NULL,
    name            VARCHAR(32) NOT NULL,
    level           INT NOT NULL,
    min_points      INT DEFAULT 0,
    discount        DECIMAL(3,2) DEFAULT 1.00 COMMENT '折扣率',
    benefits        TEXT,
    INDEX idx_restaurant (restaurant_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
