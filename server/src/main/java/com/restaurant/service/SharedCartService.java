package com.restaurant.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.*;
import java.math.BigDecimal;;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * 桌台共享购物车 - 基于 Redis
 * 
 * Redis 数据结构：
 * Key: cart:{restaurantId}:{tableId}  (Hash)
 *   Field: {dishId}_{specIds}  (菜品+规格的唯一key)
 *   Value: JSON { dishId, name, price, quantity, specIds, specs, remark, addedBy, addedByName, items[] }
 * 
 * Key: table:session:{restaurantId}:{tableId}  (Set)
 *   Member: {memberId}  (当前桌台的所有在线成员)
 * 
 * Key: table:cart:version:{restaurantId}:{tableId}  (String)
 *   Value: 版本号，每次修改+1
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SharedCartService {

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    private static final String CART_KEY_PREFIX = "cart:";
    private static final String SESSION_KEY_PREFIX = "table:session:";
    private static final String VERSION_KEY_PREFIX = "table:cart:version:";
    private static final long CART_EXPIRE_HOURS = 4;

    /**
     * 加入桌台会话
     */
    public void joinTable(Long restaurantId, Long tableId, String memberId, String memberName) {
        String sessionKey = SESSION_KEY_PREFIX + restaurantId + ":" + tableId;
        redisTemplate.opsForSet().add(sessionKey, memberId);
        redisTemplate.expire(sessionKey, CART_EXPIRE_HOURS, TimeUnit.HOURS);
        log.info("成员 {} 加入桌台 {}:{}", memberId, restaurantId, tableId);
    }

    /**
     * 离开桌台会话
     */
    public void leaveTable(Long restaurantId, Long tableId, String memberId) {
        String sessionKey = SESSION_KEY_PREFIX + restaurantId + ":" + tableId;
        redisTemplate.opsForSet().remove(sessionKey, memberId);
        log.info("成员 {} 离开桌台 {}:{}", memberId, restaurantId, tableId);
    }

    /**
     * 获取当前桌台在线成员
     */
    public Set<String> getOnlineMembers(Long restaurantId, Long tableId) {
        String sessionKey = SESSION_KEY_PREFIX + restaurantId + ":" + tableId;
        Set<String> members = redisTemplate.opsForSet().members(sessionKey);
        return members != null ? members : new HashSet<>();
    }

    /**
     * 向共享购物车添加菜品
     */
    public Map<String, Object> addItem(Long restaurantId, Long tableId, String memberId, String memberName,
                                        Long dishId, String dishName, BigDecimal price, int quantity,
                                        List<Long> specIds, String specs, String remark) {
        String cartKey = CART_KEY_PREFIX + restaurantId + ":" + tableId;
        String itemKey = dishId + "_" + (specIds != null ? specIds.stream().map(String::valueOf).collect(Collectors.joining(",")) : "none");

        // 获取或创建购物车项
        String existing = (String) redisTemplate.opsForHash().get(cartKey, itemKey);
        
        Map<String, Object> cartItem;
        int newQuantity = quantity;
        
        if (existing != null) {
            try {
                cartItem = objectMapper.readValue(existing, new TypeReference<Map<String, Object>>() {});
                int oldQty = ((Number) cartItem.get("quantity")).intValue();
                newQuantity = oldQty + quantity;
                cartItem.put("quantity", newQuantity);
                
                // 记录添加者列表
                @SuppressWarnings("unchecked")
                List<Map<String, String>> addByList = (List<Map<String, String>>) cartItem.get("addedByList");
                if (addByList == null) {
                    addByList = new ArrayList<>();
                    addByList.add(Map.of("memberId", String.valueOf(cartItem.getOrDefault("addedBy", "")),
                                         "memberName", String.valueOf(cartItem.getOrDefault("addedByName", "客人"))));
                }
                addByList.add(Map.of("memberId", memberId, "memberName", memberName));
                cartItem.put("addedByList", addByList);
            } catch (Exception e) {
                cartItem = createNewItem(dishId, dishName, price, quantity, specIds, specs, remark, memberId, memberName);
            }
        } else {
            cartItem = createNewItem(dishId, dishName, price, quantity, specIds, specs, remark, memberId, memberName);
        }

        // 存入 Redis
        try {
            String json = objectMapper.writeValueAsString(cartItem);
            redisTemplate.opsForHash().put(cartKey, itemKey, json);
            redisTemplate.expire(cartKey, CART_EXPIRE_HOURS, TimeUnit.HOURS);
        } catch (Exception e) {
            log.error("序列化购物车项失败", e);
        }

        // 递增版本号
        incrementVersion(restaurantId, tableId);

        return getAllItems(restaurantId, tableId);
    }

    /**
     * 更新购物车项数量（绝对值设置）
     */
    public Map<String, Object> updateItemQuantity(Long restaurantId, Long tableId, String memberId,
                                                   Long dishId, List<Long> specIds, int quantity) {
        String cartKey = CART_KEY_PREFIX + restaurantId + ":" + tableId;
        String itemKey = dishId + "_" + (specIds != null ? specIds.stream().map(String::valueOf).collect(Collectors.joining(",")) : "none");

        if (quantity <= 0) {
            redisTemplate.opsForHash().delete(cartKey, itemKey);
        } else {
            String existing = (String) redisTemplate.opsForHash().get(cartKey, itemKey);
            if (existing != null) {
                try {
                    Map<String, Object> cartItem = objectMapper.readValue(existing, new TypeReference<Map<String, Object>>() {});
                    cartItem.put("quantity", quantity);
                    String json = objectMapper.writeValueAsString(cartItem);
                    redisTemplate.opsForHash().put(cartKey, itemKey, json);
                } catch (Exception e) {
                    log.error("更新购物车项失败", e);
                }
            }
        }

        incrementVersion(restaurantId, tableId);
        return getAllItems(restaurantId, tableId);
    }

    /**
     * 移除购物车项
     */
    public Map<String, Object> removeItem(Long restaurantId, Long tableId, Long dishId, List<Long> specIds) {
        String cartKey = CART_KEY_PREFIX + restaurantId + ":" + tableId;
        String itemKey = dishId + "_" + (specIds != null ? specIds.stream().map(String::valueOf).collect(Collectors.joining(",")) : "none");
        
        redisTemplate.opsForHash().delete(cartKey, itemKey);
        incrementVersion(restaurantId, tableId);
        return getAllItems(restaurantId, tableId);
    }

    /**
     * 清空购物车
     */
    public void clearCart(Long restaurantId, Long tableId) {
        String cartKey = CART_KEY_PREFIX + restaurantId + ":" + tableId;
        redisTemplate.delete(cartKey);
        incrementVersion(restaurantId, tableId);
    }

    /**
     * 获取购物车所有 items
     */
    public Map<String, Object> getAllItems(Long restaurantId, Long tableId) {
        String cartKey = CART_KEY_PREFIX + restaurantId + ":" + tableId;
        Map<Object, Object> entries = redisTemplate.opsForHash().entries(cartKey);
        
        List<Map<String, Object>> items = new ArrayList<>();
        BigDecimal totalPrice = BigDecimal.ZERO;
        int totalCount = 0;

        for (Map.Entry<Object, Object> entry : entries.entrySet()) {
            try {
                Map<String, Object> item = objectMapper.readValue(entry.getValue().toString(), new TypeReference<Map<String, Object>>() {});
                items.add(item);
                int qty = ((Number) item.get("quantity")).intValue();
                // 使用 BigDecimal 避免精度问题
                BigDecimal price = new BigDecimal(item.get("price").toString());
                totalCount += qty;
                totalPrice = totalPrice.add(price.multiply(BigDecimal.valueOf(qty)));
            } catch (Exception e) {
                log.error("反序列化购物车项失败: {}", entry.getKey(), e);
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("items", items);
        result.put("totalCount", totalCount);
        result.put("totalPrice", totalPrice);
        result.put("version", getVersion(restaurantId, tableId));
        result.put("onlineMembers", getOnlineMembers(restaurantId, tableId).size());
        return result;
    }

    private Map<String, Object> createNewItem(Long dishId, String dishName, BigDecimal price, int quantity,
                                               List<Long> specIds, String specs, String remark,
                                               String memberId, String memberName) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("dishId", dishId);
        item.put("name", dishName);
        // 使用 toPlainString 保持精度
        item.put("price", price.toPlainString());
        item.put("quantity", quantity);
        item.put("specIds", specIds != null ? specIds : new ArrayList<>());
        item.put("specs", specs != null ? specs : "");
        item.put("remark", remark != null ? remark : "");
        item.put("addedBy", memberId);
        item.put("addedByName", memberName);

        List<Map<String, String>> addByList = new ArrayList<>();
        addByList.add(Map.of("memberId", memberId, "memberName", memberName));
        item.put("addedByList", addByList);

        return item;
    }

    private long incrementVersion(Long restaurantId, Long tableId) {
        String versionKey = VERSION_KEY_PREFIX + restaurantId + ":" + tableId;
        Long version = redisTemplate.opsForValue().increment(versionKey);
        redisTemplate.expire(versionKey, CART_EXPIRE_HOURS, TimeUnit.HOURS);
        return version != null ? version : 1;
    }

    private long getVersion(Long restaurantId, Long tableId) {
        String versionKey = VERSION_KEY_PREFIX + restaurantId + ":" + tableId;
        String val = redisTemplate.opsForValue().get(versionKey);
        return val != null ? Long.parseLong(val) : 0;
    }
}
