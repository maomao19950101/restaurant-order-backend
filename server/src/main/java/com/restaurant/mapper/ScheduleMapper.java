package com.restaurant.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.restaurant.entity.Schedule;
import org.apache.ibatis.annotations.Mapper;

/**
 * 员工排班Mapper
 */
@Mapper
public interface ScheduleMapper extends BaseMapper<Schedule> {
}
