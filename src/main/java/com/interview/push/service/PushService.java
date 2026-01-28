package com.interview.push.service;

import com.interview.push.entity.PushConfig;
import com.interview.push.entity.Question;

/**
 * 推送服务接口
 */
public interface PushService {
    
    /**
     * 获取用户的推送配置
     */
    PushConfig getConfig(Long userId);
    
    /**
     * 保存推送配置
     */
    void saveConfig(PushConfig config);
    
    /**
     * 获取下一道题目
     */
    Question getNextQuestion(Long userId);
    
    /**
     * 重置推送进度
     */
    void resetProgress(Long userId);
}
