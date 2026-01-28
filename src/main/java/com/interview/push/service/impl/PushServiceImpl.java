package com.interview.push.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.interview.push.common.Constants;
import com.interview.push.entity.PushConfig;
import com.interview.push.entity.PushRecord;
import com.interview.push.entity.Question;
import com.interview.push.mapper.PushConfigMapper;
import com.interview.push.mapper.PushRecordMapper;
import com.interview.push.service.PushService;
import com.interview.push.service.QuestionService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 推送服务实现
 */
@Service
@RequiredArgsConstructor
public class PushServiceImpl implements PushService {
    
    private final PushConfigMapper pushConfigMapper;
    private final PushRecordMapper pushRecordMapper;
    private final QuestionService questionService;
    
    @Override
    public PushConfig getConfig(Long userId) {
        PushConfig config = pushConfigMapper.selectOne(new LambdaQueryWrapper<PushConfig>()
                .eq(PushConfig::getUserId, userId));
        
        if (config == null) {
            // 创建默认配置
            config = new PushConfig();
            config.setUserId(userId);
            config.setPushMode(Constants.PUSH_MODE_ORDER);
            config.setCurrentIndex(0);
            pushConfigMapper.insert(config);
        }
        
        return config;
    }
    
    @Override
    public void saveConfig(PushConfig config) {
        PushConfig existing = pushConfigMapper.selectOne(new LambdaQueryWrapper<PushConfig>()
                .eq(PushConfig::getUserId, config.getUserId()));
        
        if (existing != null) {
            config.setId(existing.getId());
            pushConfigMapper.updateById(config);
        } else {
            pushConfigMapper.insert(config);
        }
    }
    
    @Override
    @Transactional
    public Question getNextQuestion(Long userId) {
        PushConfig config = getConfig(userId);
        
        List<Long> sourceIds = parseIds(config.getSourceIds());
        List<Long> categoryIds = parseIds(config.getCategoryIds());
        
        Question question;
        
        if (Constants.PUSH_MODE_RANDOM.equals(config.getPushMode())) {
            // 随机模式
            question = questionService.getRandomQuestion(sourceIds, categoryIds);
        } else {
            // 顺序模式
            question = questionService.getNextQuestion(sourceIds, categoryIds, config.getCurrentIndex());
            
            if (question != null) {
                // 更新索引
                config.setCurrentIndex(config.getCurrentIndex() + 1);
                pushConfigMapper.updateById(config);
            } else {
                // 已经到末尾，重置索引
                config.setCurrentIndex(0);
                pushConfigMapper.updateById(config);
                // 重新获取第一道题
                question = questionService.getNextQuestion(sourceIds, categoryIds, 0);
                if (question != null) {
                    config.setCurrentIndex(1);
                    pushConfigMapper.updateById(config);
                }
            }
        }
        
        if (question != null) {
            // 获取完整内容（如果内容为空会自动抓取）
            question = questionService.getQuestionWithContent(question.getId());
            
            // 记录推送
            PushRecord record = new PushRecord();
            record.setQuestionId(question.getId());
            record.setUserId(userId);
            record.setPushMode(config.getPushMode());
            record.setPushTime(LocalDateTime.now());
            pushRecordMapper.insert(record);
            
            // 增加推送次数
            questionService.incrementPushCount(question.getId());
        }
        
        return question;
    }
    
    @Override
    public void resetProgress(Long userId) {
        PushConfig config = getConfig(userId);
        config.setCurrentIndex(0);
        pushConfigMapper.updateById(config);
    }
    
    /**
     * 解析ID列表
     */
    private List<Long> parseIds(String ids) {
        if (!StringUtils.hasText(ids)) {
            return Collections.emptyList();
        }
        return Arrays.stream(ids.split(","))
                .filter(StringUtils::hasText)
                .map(String::trim)
                .map(Long::parseLong)
                .collect(Collectors.toList());
    }
}
