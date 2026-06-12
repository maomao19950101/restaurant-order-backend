package com.restaurant.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.restaurant.entity.StockRecord;
import org.apache.ibatis.annotations.Mapper;

/**
 * 库存变动记录Mapper
 */
@Mapper
public interface StockRecordMapper extends BaseMapper<StockRecord> {
}
