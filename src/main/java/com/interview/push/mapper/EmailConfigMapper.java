package com.interview.push.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.interview.push.entity.EmailConfig;
import org.apache.ibatis.annotations.Mapper;

/**
 * 邮件配置Mapper
 */
@Mapper
public interface EmailConfigMapper extends BaseMapper<EmailConfig> {
}
