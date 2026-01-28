package com.interview.push.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.interview.push.entity.PushRecord;
import org.apache.ibatis.annotations.Mapper;

/**
 * 推送记录 Mapper
 */
@Mapper
public interface PushRecordMapper extends BaseMapper<PushRecord> {
}
