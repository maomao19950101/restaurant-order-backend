-- 餐厅扫码订餐系统 - 数据库初始化

SET NAMES utf8mb4;
SET CHARACTER SET utf8mb4;

USE restaurant;

-- 餐厅集团/品牌表
CREATE TABLE IF NOT EXISTS restaurant_group (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    name            VARCHAR(100) NOT NULL COMMENT '集团/品牌名称',
    logo            VARCHAR(255) COMMENT 'Logo URL',
    contact_name    VARCHAR(50) COMMENT '联系人',
    contact_phone   VARCHAR(20) COMMENT '联系电话',
    status          TINYINT DEFAULT 1,
    created_at      DATETIME DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 餐厅
CREATE TABLE IF NOT EXISTS restaurant (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    group_id        BIGINT COMMENT '所属集团ID',
    name            VARCHAR(100) NOT NULL COMMENT '餐厅名称',
    code            VARCHAR(20) COMMENT '门店编码',
    address         VARCHAR(255) COMMENT '地址',
    phone           VARCHAR(20) COMMENT '联系电话',
    logo            VARCHAR(255) COMMENT 'Logo URL',
    business_hours  VARCHAR(100) COMMENT '营业时间',
    latitude        DECIMAL(10,7) COMMENT '纬度',
    longitude       DECIMAL(10,7) COMMENT '经度',
    status          TINYINT DEFAULT 1 COMMENT '1营业 0歇业',
    created_at      DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_group (group_id)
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
    price           DECIMAL(10,2) NOT NULL COMMENT '基础价格',
    image           VARCHAR(255) COMMENT '图片URL',
    status          TINYINT DEFAULT 1 COMMENT '1上架 0下架',
    stock           INT DEFAULT -1 COMMENT '库存，-1不限',
    sales           INT DEFAULT 0 COMMENT '销量',
    sort_order      INT DEFAULT 0,
    peak_price      DECIMAL(10,2) COMMENT '高峰价（为空则使用基础价格）',
    off_peak_price  DECIMAL(10,2) COMMENT '闲时价（为空则使用基础价格）',
    peak_hours      VARCHAR(200) COMMENT '高峰时段JSON，如[{"start":"11:00","end":"13:00"},{"start":"17:00","end":"20:00"}]',
    cost_price      DECIMAL(10,2) COMMENT '成本价（用于毛利分析）',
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
    urge_count      INT DEFAULT 0 COMMENT '催单次数',
    last_urge_time  DATETIME COMMENT '最后催单时间',
    called          TINYINT DEFAULT 0 COMMENT '是否已叫号 0未叫 1已叫',
    called_at       DATETIME COMMENT '叫号时间',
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

-- 评价表
CREATE TABLE IF NOT EXISTS review (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    order_id        BIGINT NOT NULL COMMENT '订单ID',
    order_no        VARCHAR(32) NOT NULL COMMENT '订单号',
    restaurant_id   BIGINT NOT NULL COMMENT '餐厅ID',
    user_openid     VARCHAR(64) NOT NULL COMMENT '用户openid',
    rating          TINYINT NOT NULL COMMENT '评分1-5',
    content         TEXT COMMENT '评价内容',
    tags            VARCHAR(255) COMMENT '评价标签(JSON数组)',
    is_anonymous    TINYINT DEFAULT 0 COMMENT '是否匿名 0否 1是',
    status          TINYINT DEFAULT 1 COMMENT '1正常 0隐藏',
    reply_content   TEXT COMMENT '商家回复',
    reply_time      DATETIME COMMENT '回复时间',
    created_at      DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_order (order_id),
    INDEX idx_order_no (order_no),
    INDEX idx_restaurant (restaurant_id),
    INDEX idx_user (user_openid),
    INDEX idx_rating (rating)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 评价图片表
CREATE TABLE IF NOT EXISTS review_image (
    id          BIGINT PRIMARY KEY AUTO_INCREMENT,
    review_id   BIGINT NOT NULL COMMENT '评价ID',
    image_url   VARCHAR(255) NOT NULL COMMENT '图片URL',
    sort_order  INT DEFAULT 0 COMMENT '排序',
    INDEX idx_review (review_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 会员等级表
CREATE TABLE IF NOT EXISTS member_level (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    restaurant_id   BIGINT NOT NULL COMMENT '餐厅ID',
    name            VARCHAR(50) NOT NULL COMMENT '等级名称',
    min_points      INT DEFAULT 0 COMMENT '最低积分',
    discount        DECIMAL(3,2) DEFAULT 1.00 COMMENT '折扣率（0.01-1.00）',
    benefits        TEXT COMMENT '权益描述',
    sort_order      INT DEFAULT 0,
    created_at      DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_restaurant (restaurant_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 桌台合并记录表
CREATE TABLE IF NOT EXISTS table_merge (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    restaurant_id   BIGINT NOT NULL COMMENT '餐厅ID',
    primary_table_id BIGINT NOT NULL COMMENT '主桌台ID',
    merged_table_id BIGINT NOT NULL COMMENT '合并桌台ID',
    status          TINYINT DEFAULT 1 COMMENT '1已合并 0已拆分',
    created_at      DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_primary (primary_table_id),
    INDEX idx_merged (merged_table_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 小票模板表
CREATE TABLE IF NOT EXISTS receipt_template (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    restaurant_id   BIGINT NOT NULL COMMENT '餐厅ID',
    name            VARCHAR(50) NOT NULL COMMENT '模板名称',
    content         TEXT NOT NULL COMMENT '模板内容（HTML/文本）',
    is_default      TINYINT DEFAULT 0 COMMENT '是否默认模板',
    status          TINYINT DEFAULT 1,
    created_at      DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_restaurant (restaurant_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 打印机配置表
CREATE TABLE IF NOT EXISTS printer_config (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    restaurant_id   BIGINT NOT NULL COMMENT '餐厅ID',
    name            VARCHAR(50) NOT NULL COMMENT '打印机名称',
    type            VARCHAR(20) NOT NULL COMMENT '类型：network=网络, usb=USB, bluetooth=蓝牙',
    address         VARCHAR(100) NOT NULL COMMENT '打印机地址（IP:端口 或 设备路径）',
    paper_width     INT DEFAULT 80 COMMENT '纸宽（mm）：58或80',
    copies          INT DEFAULT 1 COMMENT '打印份数',
    auto_print      TINYINT DEFAULT 0 COMMENT '自动打印',
    status          TINYINT DEFAULT 1 COMMENT '1启用 0禁用',
    created_at      DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_restaurant (restaurant_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 打印任务表
CREATE TABLE IF NOT EXISTS print_task (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    restaurant_id   BIGINT NOT NULL COMMENT '餐厅ID',
    printer_id      BIGINT NOT NULL COMMENT '打印机ID',
    order_id        BIGINT COMMENT '订单ID',
    type            VARCHAR(20) NOT NULL COMMENT '类型：receipt=小票, kitchen=厨房单, label=标签',
    content         TEXT NOT NULL COMMENT '打印内容',
    status          TINYINT DEFAULT 0 COMMENT '0待打印 1打印中 2已完成 3失败',
    error_msg       VARCHAR(255) COMMENT '错误信息',
    created_at      DATETIME DEFAULT CURRENT_TIMESTAMP,
    printed_at      DATETIME COMMENT '打印时间',
    INDEX idx_restaurant (restaurant_id),
    INDEX idx_printer (printer_id),
    INDEX idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 桌台预约表
CREATE TABLE IF NOT EXISTS reservation (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    restaurant_id   BIGINT NOT NULL COMMENT '餐厅ID',
    table_id        BIGINT COMMENT '桌台ID（可选，不指定则自动分配）',
    customer_name   VARCHAR(50) NOT NULL COMMENT '顾客姓名',
    customer_phone  VARCHAR(20) NOT NULL COMMENT '顾客手机号',
    party_size      INT NOT NULL COMMENT '用餐人数',
    reservation_time DATETIME NOT NULL COMMENT '预约时间',
    status          TINYINT DEFAULT 0 COMMENT '0待确认 1已确认 2已取消 3已完成 4已过期',
    openid          VARCHAR(64) COMMENT '顾客openid',
    remark          VARCHAR(255) COMMENT '备注',
    confirmed_at    DATETIME COMMENT '确认时间',
    cancelled_at    DATETIME COMMENT '取消时间',
    cancel_reason   VARCHAR(255) COMMENT '取消原因',
    created_at      DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_restaurant (restaurant_id),
    INDEX idx_table (table_id),
    INDEX idx_openid (openid),
    INDEX idx_reservation_time (reservation_time),
    INDEX idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 常用备注表
CREATE TABLE IF NOT EXISTS common_remark (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    restaurant_id   BIGINT NOT NULL COMMENT '餐厅ID',
    content         VARCHAR(100) NOT NULL COMMENT '备注内容',
    sort_order      INT DEFAULT 0,
    status          TINYINT DEFAULT 1 COMMENT '1启用 0禁用',
    INDEX idx_restaurant (restaurant_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 餐厅配置表（起送价、满减等）
CREATE TABLE IF NOT EXISTS restaurant_config (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    restaurant_id   BIGINT NOT NULL COMMENT '餐厅ID',
    config_key      VARCHAR(50) NOT NULL COMMENT '配置键',
    config_value    VARCHAR(255) COMMENT '配置值',
    description     VARCHAR(255) COMMENT '配置说明',
    UNIQUE KEY uk_restaurant_key (restaurant_id, config_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 插入默认常用备注
INSERT INTO common_remark (restaurant_id, content, sort_order) VALUES
(1, '不要辣', 1),
(1, '微辣', 2),
(1, '中辣', 3),
(1, '特辣', 4),
(1, '少盐', 5),
(1, '少油', 6),
(1, '不要葱', 7),
(1, '不要蒜', 8),
(1, '不要香菜', 9),
(1, '多加饭', 10),
(1, '不要冰', 11),
(1, '少糖', 12);

-- 插入默认餐厅配置
INSERT INTO restaurant_config (restaurant_id, config_key, config_value, description) VALUES
(1, 'min_order_amount', '20', '起送价'),
(1, 'delivery_fee', '0', '配送费'),
(1, 'full_reduction_1', '50:5', '满50减5'),
(1, 'full_reduction_2', '100:15', '满100减15'),
(1, 'full_reduction_3', '200:40', '满200减40');

-- 套餐表
CREATE TABLE IF NOT EXISTS combo (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    restaurant_id   BIGINT NOT NULL COMMENT '餐厅ID',
    name            VARCHAR(100) NOT NULL COMMENT '套餐名称',
    description     TEXT COMMENT '套餐描述',
    image           VARCHAR(255) COMMENT '套餐图片',
    original_price  DECIMAL(10,2) NOT NULL COMMENT '原价（单品总价）',
    combo_price     DECIMAL(10,2) NOT NULL COMMENT '套餐价',
    status          TINYINT DEFAULT 1 COMMENT '1上架 0下架',
    sort_order      INT DEFAULT 0,
    sales           INT DEFAULT 0 COMMENT '销量',
    created_at      DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_restaurant (restaurant_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 套餐明细表
CREATE TABLE IF NOT EXISTS combo_item (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    combo_id        BIGINT NOT NULL COMMENT '套餐ID',
    dish_id         BIGINT NOT NULL COMMENT '菜品ID',
    dish_name       VARCHAR(100) NOT NULL COMMENT '菜品名称快照',
    dish_price      DECIMAL(10,2) NOT NULL COMMENT '菜品单价快照',
    quantity        INT DEFAULT 1 COMMENT '数量',
    INDEX idx_combo (combo_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 食材库存表
CREATE TABLE IF NOT EXISTS ingredient (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    restaurant_id   BIGINT NOT NULL COMMENT '餐厅ID',
    name            VARCHAR(100) NOT NULL COMMENT '食材名称',
    category        VARCHAR(50) COMMENT '分类',
    unit            VARCHAR(20) NOT NULL COMMENT '单位（kg/g/个/ml等）',
    stock           DECIMAL(10,2) DEFAULT 0 COMMENT '当前库存',
    min_stock       DECIMAL(10,2) DEFAULT 0 COMMENT '最低库存预警',
    cost_price      DECIMAL(10,2) COMMENT '成本价',
    status          TINYINT DEFAULT 1 COMMENT '1启用 0禁用',
    created_at      DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_restaurant (restaurant_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 库存变动记录表
CREATE TABLE IF NOT EXISTS stock_record (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    ingredient_id   BIGINT NOT NULL COMMENT '食材ID',
    restaurant_id   BIGINT NOT NULL COMMENT '餐厅ID',
    type            VARCHAR(20) NOT NULL COMMENT '类型：in=入库, out=出库, adjust=盘点调整, waste=损耗',
    quantity        DECIMAL(10,2) NOT NULL COMMENT '变动数量（正数入库，负数出库）',
    before_stock    DECIMAL(10,2) COMMENT '变动前库存',
    after_stock     DECIMAL(10,2) COMMENT '变动后库存',
    remark          VARCHAR(255) COMMENT '备注',
    operator        VARCHAR(50) COMMENT '操作人',
    created_at      DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_ingredient (ingredient_id),
    INDEX idx_restaurant (restaurant_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 采购记录表
CREATE TABLE IF NOT EXISTS purchase_order (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    restaurant_id   BIGINT NOT NULL COMMENT '餐厅ID',
    order_no        VARCHAR(32) NOT NULL COMMENT '采购单号',
    supplier        VARCHAR(100) COMMENT '供应商',
    total_amount    DECIMAL(10,2) COMMENT '总金额',
    status          TINYINT DEFAULT 0 COMMENT '0待确认 1已确认 2已入库 3已取消',
    remark          VARCHAR(255) COMMENT '备注',
    operator        VARCHAR(50) COMMENT '操作人',
    created_at      DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_restaurant (restaurant_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 采购明细表
CREATE TABLE IF NOT EXISTS purchase_order_item (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    order_id        BIGINT NOT NULL COMMENT '采购单ID',
    ingredient_id   BIGINT NOT NULL COMMENT '食材ID',
    quantity        DECIMAL(10,2) NOT NULL COMMENT '采购数量',
    price           DECIMAL(10,2) COMMENT '单价',
    subtotal        DECIMAL(10,2) COMMENT '小计',
    INDEX idx_order (order_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 员工排班表
CREATE TABLE IF NOT EXISTS schedule (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    restaurant_id   BIGINT NOT NULL COMMENT '餐厅ID',
    admin_user_id   BIGINT NOT NULL COMMENT '员工ID',
    schedule_date   DATE NOT NULL COMMENT '排班日期',
    shift           VARCHAR(20) NOT NULL COMMENT '班次：morning=早班, afternoon=中班, evening=晚班, full=全天',
    start_time      TIME COMMENT '上班时间',
    end_time        TIME COMMENT '下班时间',
    status          TINYINT DEFAULT 1 COMMENT '1正常 0取消',
    remark          VARCHAR(255) COMMENT '备注',
    created_at      DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_restaurant (restaurant_id),
    INDEX idx_user (admin_user_id),
    INDEX idx_date (schedule_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 考勤记录表
CREATE TABLE IF NOT EXISTS attendance (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    restaurant_id   BIGINT NOT NULL COMMENT '餐厅ID',
    admin_user_id   BIGINT NOT NULL COMMENT '员工ID',
    schedule_id     BIGINT COMMENT '排班ID',
    attendance_date DATE NOT NULL COMMENT '考勤日期',
    clock_in        DATETIME COMMENT '上班打卡时间',
    clock_out       DATETIME COMMENT '下班打卡时间',
    status          TINYINT DEFAULT 0 COMMENT '0正常 1迟到 2早退 3缺勤 4请假',
    remark          VARCHAR(255) COMMENT '备注',
    created_at      DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_restaurant (restaurant_id),
    INDEX idx_user (admin_user_id),
    INDEX idx_date (attendance_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 消息模板表
CREATE TABLE IF NOT EXISTS message_template (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    restaurant_id   BIGINT COMMENT '餐厅ID（NULL为系统级）',
    code            VARCHAR(50) NOT NULL COMMENT '模板编码',
    name            VARCHAR(100) NOT NULL COMMENT '模板名称',
    type            VARCHAR(20) NOT NULL COMMENT '类型：wechat=微信, sms=短信, site=站内信',
    content         TEXT NOT NULL COMMENT '模板内容',
    variables       VARCHAR(500) COMMENT '变量说明(JSON)',
    status          TINYINT DEFAULT 1 COMMENT '1启用 0禁用',
    created_at      DATETIME DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_code (restaurant_id, code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 消息发送记录表
CREATE TABLE IF NOT EXISTS message_log (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    restaurant_id   BIGINT NOT NULL COMMENT '餐厅ID',
    template_code   VARCHAR(50) NOT NULL COMMENT '模板编码',
    type            VARCHAR(20) NOT NULL COMMENT '类型：wechat=微信, sms=短信, site=站内信',
    receiver        VARCHAR(100) NOT NULL COMMENT '接收者（openid/手机号/用户ID）',
    content         TEXT COMMENT '发送内容',
    status          TINYINT DEFAULT 0 COMMENT '0待发送 1已发送 2发送失败',
    error_msg       VARCHAR(255) COMMENT '错误信息',
    sent_at         DATETIME COMMENT '发送时间',
    created_at      DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_restaurant (restaurant_id),
    INDEX idx_receiver (receiver),
    INDEX idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 站内消息表
CREATE TABLE IF NOT EXISTS site_message (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    restaurant_id   BIGINT NOT NULL COMMENT '餐厅ID',
    user_type       VARCHAR(20) NOT NULL COMMENT '用户类型：customer=顾客, admin=管理员',
    user_id         VARCHAR(64) NOT NULL COMMENT '用户ID（openid/管理员ID）',
    title           VARCHAR(100) NOT NULL COMMENT '消息标题',
    content         TEXT COMMENT '消息内容',
    type            VARCHAR(20) COMMENT '类型：order=订单, system=系统, promotion=营销',
    ref_id          VARCHAR(64) COMMENT '关联ID（订单号等）',
    is_read         TINYINT DEFAULT 0 COMMENT '0未读 1已读',
    created_at      DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_user (user_type, user_id),
    INDEX idx_restaurant (restaurant_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 外卖平台配置表
CREATE TABLE IF NOT EXISTS platform_config (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    restaurant_id   BIGINT NOT NULL COMMENT '餐厅ID',
    platform        VARCHAR(20) NOT NULL COMMENT '平台：meituan=美团, ele=饿了么',
    app_key         VARCHAR(100) COMMENT '应用Key',
    app_secret      VARCHAR(100) COMMENT '应用Secret',
    shop_id         VARCHAR(50) COMMENT '店铺ID',
    access_token    VARCHAR(500) COMMENT '访问令牌',
    refresh_token   VARCHAR(500) COMMENT '刷新令牌',
    token_expire    DATETIME COMMENT '令牌过期时间',
    status          TINYINT DEFAULT 1 COMMENT '1启用 0禁用',
    config_json     TEXT COMMENT '其他配置(JSON)',
    created_at      DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_restaurant_platform (restaurant_id, platform)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 外卖订单关联表
CREATE TABLE IF NOT EXISTS platform_order (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    restaurant_id   BIGINT NOT NULL COMMENT '餐厅ID',
    platform        VARCHAR(20) NOT NULL COMMENT '平台：meituan=美团, ele=饿了么',
    platform_order_id VARCHAR(64) NOT NULL COMMENT '平台订单号',
    order_id        BIGINT COMMENT '系统订单ID',
    order_no        VARCHAR(32) COMMENT '系统订单号',
    status          VARCHAR(20) COMMENT '平台订单状态',
    raw_data        TEXT COMMENT '原始订单数据(JSON)',
    created_at      DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_platform_order (platform, platform_order_id),
    INDEX idx_restaurant (restaurant_id),
    INDEX idx_system_order (order_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 收银台配置表
CREATE TABLE IF NOT EXISTS pos_config (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    restaurant_id   BIGINT NOT NULL COMMENT '餐厅ID',
    pos_name        VARCHAR(50) COMMENT '收银台名称',
    printer_type    VARCHAR(20) COMMENT '打印机类型：usb=USB, network=网络, bluetooth=蓝牙',
    printer_address VARCHAR(100) COMMENT '打印机地址',
    auto_print      TINYINT DEFAULT 1 COMMENT '自动打印小票',
    cash_drawer     TINYINT DEFAULT 0 COMMENT '是否有钱箱',
    barcode_scanner TINYINT DEFAULT 0 COMMENT '是否有扫码枪',
    config_json     TEXT COMMENT '其他配置(JSON)',
    created_at      DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_restaurant (restaurant_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 会员表
CREATE TABLE IF NOT EXISTS member (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    restaurant_id   BIGINT NOT NULL COMMENT '餐厅ID',
    openid          VARCHAR(64) NOT NULL COMMENT '微信openid',
    nickname        VARCHAR(50) COMMENT '昵称',
    avatar          VARCHAR(255) COMMENT '头像',
    phone           VARCHAR(20) COMMENT '手机号',
    level_id        BIGINT DEFAULT 1 COMMENT '会员等级ID',
    points          INT DEFAULT 0 COMMENT '当前积分',
    total_points    INT DEFAULT 0 COMMENT '累计积分',
    total_spent     DECIMAL(12,2) DEFAULT 0.00 COMMENT '累计消费',
    order_count     INT DEFAULT 0 COMMENT '订单数量',
    status          TINYINT DEFAULT 1 COMMENT '1正常 0禁用',
    created_at      DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_restaurant_openid (restaurant_id, openid),
    INDEX idx_phone (phone)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 积分记录表
CREATE TABLE IF NOT EXISTS points_record (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    member_id       BIGINT NOT NULL COMMENT '会员ID',
    restaurant_id   BIGINT NOT NULL COMMENT '餐厅ID',
    order_no        VARCHAR(32) COMMENT '关联订单号',
    points          INT NOT NULL COMMENT '积分变动（正数增加，负数减少）',
    type            VARCHAR(20) NOT NULL COMMENT '类型：order=订单, exchange=兑换, refund=退款, gift=赠送',
    description     VARCHAR(255) COMMENT '描述',
    created_at      DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_member (member_id),
    INDEX idx_order (order_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 优惠券模板表
CREATE TABLE IF NOT EXISTS coupon_template (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    restaurant_id   BIGINT NOT NULL COMMENT '餐厅ID',
    name            VARCHAR(100) NOT NULL COMMENT '优惠券名称',
    type            VARCHAR(20) NOT NULL COMMENT '类型：fixed=满减, discount=折扣, free=免单',
    value           DECIMAL(10,2) NOT NULL COMMENT '优惠值（固定金额或折扣率）',
    min_amount      DECIMAL(10,2) DEFAULT 0.00 COMMENT '最低消费金额',
    max_discount    DECIMAL(10,2) COMMENT '最大优惠金额（折扣券用）',
    total_count     INT DEFAULT -1 COMMENT '发放总量（-1不限）',
    used_count      INT DEFAULT 0 COMMENT '已使用数量',
    start_time      DATETIME COMMENT '开始时间',
    end_time        DATETIME COMMENT '结束时间',
    status          TINYINT DEFAULT 1 COMMENT '1启用 0禁用',
    created_at      DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_restaurant (restaurant_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 用户优惠券表
CREATE TABLE IF NOT EXISTS user_coupon (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    member_id       BIGINT NOT NULL COMMENT '会员ID',
    template_id     BIGINT NOT NULL COMMENT '优惠券模板ID',
    restaurant_id   BIGINT NOT NULL COMMENT '餐厅ID',
    order_no        VARCHAR(32) COMMENT '使用的订单号',
    status          TINYINT DEFAULT 0 COMMENT '0未使用 1已使用 2已过期',
    received_at     DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '领取时间',
    used_at         DATETIME COMMENT '使用时间',
    expire_at       DATETIME COMMENT '过期时间',
    INDEX idx_member (member_id),
    INDEX idx_template (template_id),
    INDEX idx_restaurant (restaurant_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 插入默认会员等级
INSERT INTO member_level (restaurant_id, name, min_points, discount, benefits, sort_order) VALUES
(1, '普通会员', 0, 1.00, '基础权益', 1),
(1, '银卡会员', 1000, 0.95, '9.5折优惠', 2),
(1, '金卡会员', 5000, 0.90, '9折优惠，优先接单', 3),
(1, '钻石会员', 20000, 0.85, '8.5折优惠，优先接单，专属客服', 4);
