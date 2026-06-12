package com.restaurant.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.restaurant.entity.ComboItem;
import org.apache.ibatis.annotations.Mapper;

/**
 * 套餐明细Mapper
 */
@Mapper
public interface ComboItemMapper extends BaseMapper<ComboItem> {
}
