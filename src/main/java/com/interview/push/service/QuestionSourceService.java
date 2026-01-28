package com.interview.push.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.interview.push.entity.QuestionSource;

import java.util.List;

/**
 * 题库来源服务接口
 */
public interface QuestionSourceService extends IService<QuestionSource> {
    
    /**
     * 获取所有启用的题库来源
     */
    List<QuestionSource> listEnabled();
    
    /**
     * 同步题库数据
     */
    void syncSource(Long sourceId);
}
