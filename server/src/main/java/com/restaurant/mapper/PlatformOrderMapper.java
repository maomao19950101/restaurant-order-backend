package com.restaurant.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.restaurant.entity.PlatformOrder;
import org.apache.ibatis.annotations.Mapper;

/**
 * 外卖订单关联Mapper
 */
@Mapper
public interface PlatformOrderMapper extends BaseMapper<PlatformOrder> {
}
