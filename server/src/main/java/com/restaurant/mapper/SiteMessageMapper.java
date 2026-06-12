package com.restaurant.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.restaurant.entity.SiteMessage;
import org.apache.ibatis.annotations.Mapper;

/**
 * 站内消息Mapper
 */
@Mapper
public interface SiteMessageMapper extends BaseMapper<SiteMessage> {
}
