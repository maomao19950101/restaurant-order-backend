package com.restaurant.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.restaurant.entity.Reservation;
import org.apache.ibatis.annotations.Mapper;

/**
 * 桌台预约Mapper
 */
@Mapper
public interface ReservationMapper extends BaseMapper<Reservation> {
}
