package com.interview.push.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.interview.push.entity.PushConfig;
import org.apache.ibatis.annotations.Mapper;

/**
 * 推送配置 Mapper
 */
@Mapper
public interface PushConfigMapper extends BaseMapper<PushConfig> {
}
