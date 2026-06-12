package com.restaurant.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurant.common.BusinessException;
import com.restaurant.common.Constants;
import com.restaurant.entity.Order;
import com.restaurant.entity.Review;
import com.restaurant.entity.ReviewImage;
import com.restaurant.mapper.OrderMapper;
import com.restaurant.mapper.ReviewImageMapper;
import com.restaurant.mapper.ReviewMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/**
 * 评价服务 - 处理评价相关业务逻辑
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReviewService {

    private final ReviewMapper reviewMapper;
    private final ReviewImageMapper reviewImageMapper;
    private final OrderMapper orderMapper;
    private final ObjectMapper objectMapper;

    /**
     * 提交评价
     */
    @Transactional
    public Map<String, Object> submitReview(String orderNo, String userOpenid, Integer rating,
                                             String content, List<String> tags, List<String> imageUrls,
                                             Boolean isAnonymous) {
        // 验证评分
        if (rating == null || rating < 1 || rating > 5) {
            throw new BusinessException("评分必须在1-5之间");
        }

        // 查询订单
        Order order = orderMapper.selectOne(
                new LambdaQueryWrapper<Order>().eq(Order::getOrderNo, orderNo));
        if (order == null) {
            throw new BusinessException("订单不存在");
        }

        // 验证订单状态（只有已完成的订单才能评价）
        if (order.getStatus() != Constants.ORDER_COMPLETED) {
            throw new BusinessException("订单未完成，无法评价");
        }

        // 验证是否已评价
        Long existCount = reviewMapper.selectCount(
                new LambdaQueryWrapper<Review>().eq(Review::getOrderNo, orderNo));
        if (existCount > 0) {
            throw new BusinessException("该订单已评价");
        }

        // 创建评价
        Review review = new Review();
        review.setOrderId(order.getId());
        review.setOrderNo(orderNo);
        review.setRestaurantId(order.getRestaurantId());
        review.setUserOpenid(userOpenid);
        review.setRating(rating);
        review.setContent(content);
        review.setIsAnonymous(Boolean.TRUE.equals(isAnonymous) ? 1 : 0);
        review.setStatus(1);

        // 处理标签
        if (tags != null && !tags.isEmpty()) {
            try {
                review.setTags(objectMapper.writeValueAsString(tags));
            } catch (Exception e) {
                log.warn("序列化标签失败", e);
            }
        }

        reviewMapper.insert(review);

        // 保存评价图片
        if (imageUrls != null && !imageUrls.isEmpty()) {
            for (int i = 0; i < imageUrls.size(); i++) {
                ReviewImage image = new ReviewImage();
                image.setReviewId(review.getId());
                image.setImageUrl(imageUrls.get(i));
                image.setSortOrder(i);
                reviewImageMapper.insert(image);
            }
        }

        log.info("订单 {} 评价成功，评分: {}", orderNo, rating);

        // 返回结果
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("reviewId", review.getId());
        result.put("orderNo", orderNo);
        result.put("rating", rating);
        result.put("createdAt", review.getCreatedAt());
        return result;
    }

    /**
     * 获取订单评价
     */
    public Map<String, Object> getOrderReview(String orderNo) {
        Review review = reviewMapper.selectOne(
                new LambdaQueryWrapper<Review>().eq(Review::getOrderNo, orderNo));
        if (review == null) {
            return null;
        }

        // 查询评价图片
        List<ReviewImage> images = reviewImageMapper.selectList(
                new LambdaQueryWrapper<ReviewImage>()
                        .eq(ReviewImage::getReviewId, review.getId())
                        .orderByAsc(ReviewImage::getSortOrder));
        review.setImages(images);

        // 解析标签
        parseTags(review);

        return convertToMap(review);
    }

    /**
     * 获取餐厅评价列表（分页）
     */
    public Map<String, Object> getRestaurantReviews(Long restaurantId, Integer rating,
                                                      int page, int size) {
        Page<Review> pageParam = new Page<>(page, size);

        LambdaQueryWrapper<Review> wrapper = new LambdaQueryWrapper<Review>()
                .eq(Review::getRestaurantId, restaurantId)
                .eq(Review::getStatus, 1);

        if (rating != null) {
            wrapper.eq(Review::getRating, rating);
        }

        wrapper.orderByDesc(Review::getCreatedAt);

        reviewMapper.selectPage(pageParam, wrapper);

        // 查询评价图片和解析标签
        List<Map<String, Object>> records = new ArrayList<>();
        for (Review review : pageParam.getRecords()) {
            List<ReviewImage> images = reviewImageMapper.selectList(
                    new LambdaQueryWrapper<ReviewImage>()
                            .eq(ReviewImage::getReviewId, review.getId())
                            .orderByAsc(ReviewImage::getSortOrder));
            review.setImages(images);
            parseTags(review);
            records.add(convertToMap(review));
        }

        // 计算统计数据
        Map<String, Object> stats = getReviewStats(restaurantId);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("records", records);
        result.put("total", pageParam.getTotal());
        result.put("pages", pageParam.getPages());
        result.put("current", page);
        result.put("size", size);
        result.put("stats", stats);
        return result;
    }

    /**
     * 获取用户评价列表
     */
    public List<Map<String, Object>> getUserReviews(String userOpenid, int page, int size) {
        List<Review> reviews = reviewMapper.selectList(
                new LambdaQueryWrapper<Review>()
                        .eq(Review::getUserOpenid, userOpenid)
                        .orderByDesc(Review::getCreatedAt)
                        .last("LIMIT " + size + " OFFSET " + (page - 1) * size));

        List<Map<String, Object>> result = new ArrayList<>();
        for (Review review : reviews) {
            List<ReviewImage> images = reviewImageMapper.selectList(
                    new LambdaQueryWrapper<ReviewImage>()
                            .eq(ReviewImage::getReviewId, review.getId())
                            .orderByAsc(ReviewImage::getSortOrder));
            review.setImages(images);
            parseTags(review);
            result.add(convertToMap(review));
        }
        return result;
    }

    /**
     * 商家回复评价
     */
    @Transactional
    public Map<String, Object> replyReview(Long reviewId, String replyContent) {
        Review review = reviewMapper.selectById(reviewId);
        if (review == null) {
            throw new BusinessException("评价不存在");
        }

        if (review.getReplyContent() != null && !review.getReplyContent().isEmpty()) {
            throw new BusinessException("该评价已回复");
        }

        review.setReplyContent(replyContent);
        review.setReplyTime(LocalDateTime.now());
        reviewMapper.updateById(review);

        log.info("评价 {} 回复成功", reviewId);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("reviewId", reviewId);
        result.put("replyContent", replyContent);
        result.put("replyTime", review.getReplyTime());
        return result;
    }

    /**
     * 更新评价状态（显示/隐藏）
     */
    @Transactional
    public void updateReviewStatus(Long reviewId, Integer status) {
        Review review = reviewMapper.selectById(reviewId);
        if (review == null) {
            throw new BusinessException("评价不存在");
        }

        review.setStatus(status);
        reviewMapper.updateById(review);

        log.info("评价 {} 状态更新为 {}", reviewId, status);
    }

    /**
     * 获取评价统计
     */
    public Map<String, Object> getReviewStats(Long restaurantId) {
        // 查询所有有效评价
        List<Review> reviews = reviewMapper.selectList(
                new LambdaQueryWrapper<Review>()
                        .eq(Review::getRestaurantId, restaurantId)
                        .eq(Review::getStatus, 1));

        int totalReviews = reviews.size();
        if (totalReviews == 0) {
            Map<String, Object> stats = new LinkedHashMap<>();
            stats.put("totalReviews", 0);
            stats.put("averageRating", 0);
            stats.put("ratingDistribution", Map.of(1, 0, 2, 0, 3, 0, 4, 0, 5, 0));
            return stats;
        }

        // 计算平均分
        double averageRating = reviews.stream()
                .mapToInt(Review::getRating)
                .average()
                .orElse(0);

        // 计算各星级数量
        Map<Integer, Long> distribution = new HashMap<>();
        for (int i = 1; i <= 5; i++) {
            final int rating = i;
            long count = reviews.stream()
                    .filter(r -> r.getRating() == rating)
                    .count();
            distribution.put(i, count);
        }

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("totalReviews", totalReviews);
        stats.put("averageRating", Math.round(averageRating * 10) / 10.0);
        stats.put("ratingDistribution", distribution);
        return stats;
    }

    /**
     * 检查订单是否已评价
     */
    public boolean isReviewed(String orderNo) {
        Long count = reviewMapper.selectCount(
                new LambdaQueryWrapper<Review>().eq(Review::getOrderNo, orderNo));
        return count > 0;
    }

    /**
     * 解析标签
     */
    private void parseTags(Review review) {
        if (review.getTags() != null && !review.getTags().isEmpty()) {
            try {
                List<String> tagList = objectMapper.readValue(review.getTags(),
                        new TypeReference<List<String>>() {});
                review.setTagList(tagList);
            } catch (Exception e) {
                log.warn("解析标签失败: {}", review.getTags(), e);
                review.setTagList(new ArrayList<>());
            }
        } else {
            review.setTagList(new ArrayList<>());
        }
    }

    /**
     * 转换为Map
     */
    private Map<String, Object> convertToMap(Review review) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", review.getId());
        map.put("orderNo", review.getOrderNo());
        map.put("rating", review.getRating());
        map.put("content", review.getContent());
        map.put("tags", review.getTagList());
        map.put("isAnonymous", review.getIsAnonymous() == 1);
        map.put("images", review.getImages());
        map.put("replyContent", review.getReplyContent());
        map.put("replyTime", review.getReplyTime());
        map.put("createdAt", review.getCreatedAt());

        // 处理用户显示
        if (review.getIsAnonymous() == 1) {
            map.put("userName", "匿名用户");
        } else {
            // 简单处理：显示openid的后4位
            String openid = review.getUserOpenid();
            map.put("userName", "用户" + (openid.length() > 4 ? openid.substring(openid.length() - 4) : openid));
        }

        return map;
    }
}
