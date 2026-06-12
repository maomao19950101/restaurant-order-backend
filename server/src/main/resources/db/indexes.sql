-- 餐厅扫码订餐系统 - 索引优化脚本

USE restaurant;

-- 订单表索引优化
-- 复合索引：餐厅ID + 状态 + 创建时间（用于订单列表和统计查询）
ALTER TABLE `order` ADD INDEX idx_restaurant_status_created (restaurant_id, status, created_at);

-- 复合索引：桌台ID + 状态（用于桌台当前订单查询）
ALTER TABLE `order` ADD INDEX idx_table_status (table_id, status);

-- 复合索引：openid + 创建时间（用于用户订单列表查询）
ALTER TABLE `order` ADD INDEX idx_openid_created (openid, created_at);

-- 订单明细表索引优化
-- 复合索引：订单ID + 状态（用于厨房按订单查询待制作菜品）
ALTER TABLE order_item ADD INDEX idx_order_status (order_id, status);

-- 复合索引：菜品ID + 状态（用于菜品销量统计）
ALTER TABLE order_item ADD INDEX idx_dish_status (dish_id, status);

-- 菜品表索引优化
-- 复合索引：餐厅ID + 分类ID + 状态（用于菜单查询）
ALTER TABLE dish ADD INDEX idx_restaurant_category_status (restaurant_id, category_id, status);

-- 复合索引：餐厅ID + 状态 + 排序（用于菜品列表排序）
ALTER TABLE dish ADD INDEX idx_restaurant_status_sort (restaurant_id, status, sort_order);

-- 管理员表索引优化
-- 复合索引：餐厅ID + 状态（用于餐厅管理员列表）
ALTER TABLE admin_user ADD INDEX idx_restaurant_status (restaurant_id, status);

-- 支付表索引优化
-- 复合索引：订单ID + 状态（用于订单支付状态查询）
ALTER TABLE payment ADD INDEX idx_order_status (order_id, status);
