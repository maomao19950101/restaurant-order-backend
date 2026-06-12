package com.restaurant.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.restaurant.entity.Ingredient;
import org.apache.ibatis.annotations.Mapper;

/**
 * 食材库存Mapper
 */
@Mapper
public interface IngredientMapper extends BaseMapper<Ingredient> {
}
