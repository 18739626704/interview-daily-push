package com.interview.push.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.interview.push.entity.QuestionSource;
import com.interview.push.mapper.QuestionSourceMapper;
import com.interview.push.service.QuestionSourceService;
import com.interview.push.service.YuqueParserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 题库来源服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class QuestionSourceServiceImpl extends ServiceImpl<QuestionSourceMapper, QuestionSource> implements QuestionSourceService {
    
    private final YuqueParserService yuqueParserService;
    
    @Override
    public List<QuestionSource> listEnabled() {
        return list(new LambdaQueryWrapper<QuestionSource>()
                .eq(QuestionSource::getStatus, 1)
                .orderByDesc(QuestionSource::getCreatedTime));
    }
    
    @Override
    @Async
    public void syncSource(Long sourceId) {
        QuestionSource source = getById(sourceId);
        if (source == null) {
            log.error("题库来源不存在: {}", sourceId);
            return;
        }
        
        try {
            // 更新同步状态为同步中
            source.setSyncStatus(1);
            source.setSyncMessage("正在同步...");
            updateById(source);
            
            // 根据来源类型选择解析器
            YuqueParserServiceImpl.ParseResult result = null;
            if ("yuque".equals(source.getSourceType()) || source.getSourceType() == null) {
                result = yuqueParserService.parseAndSave(source);
            }
            
            if (result != null && result.success) {
                // 更新同步状态为已同步
                source.setSyncStatus(2);
                source.setSyncMessage(String.format("同步成功：%d个分类，%d道题目", 
                        result.categoryCount, result.questionCount));
                source.setLastSyncTime(LocalDateTime.now());
                updateById(source);
                log.info("题库同步成功: {}, 分类: {}, 题目: {}", 
                        source.getName(), result.categoryCount, result.questionCount);
            } else {
                // 同步失败
                source.setSyncStatus(3);
                source.setSyncMessage(result != null ? result.errorMessage : "未知错误");
                source.setLastSyncTime(LocalDateTime.now());
                updateById(source);
                log.warn("题库同步失败: {}, 原因: {}", source.getName(), 
                        result != null ? result.errorMessage : "未知错误");
            }
            
        } catch (Exception e) {
            log.error("题库同步异常: {}", source.getName(), e);
            source.setSyncStatus(3);
            source.setSyncMessage("同步异常: " + e.getMessage());
            source.setLastSyncTime(LocalDateTime.now());
            updateById(source);
        }
    }
}
