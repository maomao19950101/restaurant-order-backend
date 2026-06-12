package com.restaurant.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.restaurant.entity.MessageLog;
import org.apache.ibatis.annotations.Mapper;

/**
 * 消息发送记录Mapper
 */
@Mapper
public interface MessageLogMapper extends BaseMapper<MessageLog> {
}
