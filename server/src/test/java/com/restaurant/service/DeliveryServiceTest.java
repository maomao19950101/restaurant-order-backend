package com.restaurant.service;

import com.restaurant.entity.DeliveryAddress;
import com.restaurant.entity.Restaurant;
import com.restaurant.mapper.RestaurantMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DeliveryServiceTest {

    @Mock
    private RestaurantMapper restaurantMapper;

    @InjectMocks
    private DeliveryService deliveryService;

    private Restaurant restaurant;
    private DeliveryAddress nearbyAddress;
    private DeliveryAddress farAddress;

    @BeforeEach
    void setUp() {
        restaurant = new Restaurant();
        restaurant.setId(1L);
        restaurant.setLatitude(new BigDecimal("39.9042"));
        restaurant.setLongitude(new BigDecimal("116.4074"));

        nearbyAddress = new DeliveryAddress();
        nearbyAddress.setLatitude(new BigDecimal("39.9100"));
        nearbyAddress.setLongitude(new BigDecimal("116.4100"));

        farAddress = new DeliveryAddress();
        farAddress.setLatitude(new BigDecimal("40.5000"));
        farAddress.setLongitude(new BigDecimal("117.0000"));
    }

    @Test
    void deliveryFee_freeWhenOrderAboveThreshold() {
        BigDecimal fee = deliveryService.calculateDeliveryFee(1L, nearbyAddress, new BigDecimal("50"));
        assertEquals(0, fee.compareTo(BigDecimal.ZERO));
    }

    @Test
    void deliveryFee_baseFeeWhenNoCoordinates() {
        when(restaurantMapper.selectById(1L)).thenReturn(new Restaurant());
        BigDecimal fee = deliveryService.calculateDeliveryFee(1L, new DeliveryAddress(), new BigDecimal("10"));
        assertEquals(0, fee.compareTo(new BigDecimal("3.00")));
    }

    @Test
    void deliveryFee_calculatedByDistance() {
        when(restaurantMapper.selectById(1L)).thenReturn(restaurant);
        BigDecimal fee = deliveryService.calculateDeliveryFee(1L, nearbyAddress, new BigDecimal("10"));
        assertTrue(fee.compareTo(BigDecimal.ZERO) > 0);
    }

    @Test
    void deliveryFee_negativeWhenOutOfRange() {
        when(restaurantMapper.selectById(1L)).thenReturn(restaurant);
        BigDecimal fee = deliveryService.calculateDeliveryFee(1L, farAddress, new BigDecimal("10"));
        assertTrue(fee.compareTo(BigDecimal.ZERO) < 0);
    }

    @Test
    void estimateMinutes_defaultWhenNoCoordinates() {
        when(restaurantMapper.selectById(1L)).thenReturn(new Restaurant());
        int minutes = deliveryService.estimateDeliveryMinutes(1L, new DeliveryAddress());
        assertEquals(30, minutes);
    }

    @Test
    void estimateMinutes_basedOnDistance() {
        when(restaurantMapper.selectById(1L)).thenReturn(restaurant);
        int minutes = deliveryService.estimateDeliveryMinutes(1L, nearbyAddress);
        assertTrue(minutes >= 20);
        assertTrue(minutes <= 60);
    }
}
