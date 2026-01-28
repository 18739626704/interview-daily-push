package com.interview.push.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.IService;
import com.interview.push.entity.Question;

import java.util.List;
import java.util.Map;

/**
 * 题目服务接口
 */
public interface QuestionService extends IService<Question> {
    
    /**
     * 分页查询题目
     */
    IPage<Question> pageQuestions(Integer pageNum, Integer pageSize, Long sourceId, Long categoryId, String keyword);
    
    /**
     * 获取下一道题目（顺序模式）
     */
    Question getNextQuestion(List<Long> sourceIds, List<Long> categoryIds, Integer currentIndex);
    
    /**
     * 获取随机题目
     */
    Question getRandomQuestion(List<Long> sourceIds, List<Long> categoryIds);
    
    /**
     * 统计题目总数
     */
    long countByCondition(List<Long> sourceIds, List<Long> categoryIds);
    
    /**
     * 增加查看次数
     */
    void incrementViewCount(Long questionId);
    
    /**
     * 增加推送次数
     */
    void incrementPushCount(Long questionId);
    
    /**
     * 获取题目详情（包含内容）
     * 如果内容为空，会尝试从原文链接抓取
     */
    Question getQuestionWithContent(Long questionId);
    
    /**
     * 获取语雀文档内容（用于内部链接跳转）
     */
    Map<String, String> fetchYuqueDocContent(String url);
}
