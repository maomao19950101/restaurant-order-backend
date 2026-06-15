package com.restaurant.service;

import com.restaurant.entity.DeliveryAddress;
import com.restaurant.entity.Restaurant;
import com.restaurant.mapper.RestaurantMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Service
@RequiredArgsConstructor
public class DeliveryService {

    private final RestaurantMapper restaurantMapper;

    private static final BigDecimal BASE_FEE = new BigDecimal("3.00");
    private static final BigDecimal PER_KM_FEE = new BigDecimal("1.00");
    private static final BigDecimal FREE_THRESHOLD = new BigDecimal("30.00");
    private static final double MAX_DELIVERY_KM = 5.0;

    public BigDecimal calculateDeliveryFee(Long restaurantId, DeliveryAddress address,
                                            BigDecimal orderAmount) {
        if (orderAmount.compareTo(FREE_THRESHOLD) >= 0) {
            return BigDecimal.ZERO;
        }

        Restaurant restaurant = restaurantMapper.selectById(restaurantId);
        if (restaurant == null || restaurant.getLatitude() == null || address.getLatitude() == null) {
            return BASE_FEE;
        }

        double distance = haversine(
                restaurant.getLatitude().doubleValue(), restaurant.getLongitude().doubleValue(),
                address.getLatitude().doubleValue(), address.getLongitude().doubleValue());

        if (distance > MAX_DELIVERY_KM) {
            return BigDecimal.valueOf(-1);
        }

        BigDecimal distanceFee = PER_KM_FEE.multiply(BigDecimal.valueOf(Math.ceil(distance)));
        return BASE_FEE.add(distanceFee).setScale(2, RoundingMode.HALF_UP);
    }

    public int estimateDeliveryMinutes(Long restaurantId, DeliveryAddress address) {
        Restaurant restaurant = restaurantMapper.selectById(restaurantId);
        if (restaurant == null || restaurant.getLatitude() == null || address.getLatitude() == null) {
            return 30;
        }

        double distance = haversine(
                restaurant.getLatitude().doubleValue(), restaurant.getLongitude().doubleValue(),
                address.getLatitude().doubleValue(), address.getLongitude().doubleValue());

        return (int) (20 + Math.ceil(distance) * 5);
    }

    private double haversine(double lat1, double lon1, double lat2, double lon2) {
        double R = 6371;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return R * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }
}
