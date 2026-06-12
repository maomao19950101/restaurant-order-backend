package com.restaurant.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.restaurant.entity.RestaurantConfig;
import org.apache.ibatis.annotations.Mapper;

/**
 * 餐厅配置Mapper
 */
@Mapper
public interface RestaurantConfigMapper extends BaseMapper<RestaurantConfig> {
}
