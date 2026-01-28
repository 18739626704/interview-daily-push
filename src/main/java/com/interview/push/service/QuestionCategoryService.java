package com.interview.push.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.interview.push.entity.QuestionCategory;

import java.util.List;

/**
 * 分类服务接口
 */
public interface QuestionCategoryService extends IService<QuestionCategory> {
    
    /**
     * 获取题库来源下的分类树
     */
    List<QuestionCategory> getTreeBySourceId(Long sourceId);
    
    /**
     * 获取所有分类（带题目数量）
     */
    List<QuestionCategory> listWithQuestionCount();
    
    /**
     * 获取所有分类（树形结构，带题目数量，包含子分类题目数）
     */
    List<QuestionCategory> getTreeWithQuestionCount();
    
    /**
     * 获取分类及其所有子分类的ID列表
     * @param categoryId 分类ID
     * @return 包含该分类及所有子分类的ID列表
     */
    List<Long> getCategoryIdsWithChildren(Long categoryId);
    
    /**
     * 获取多个分类及其所有子分类的ID列表
     * @param categoryIds 分类ID列表
     * @return 包含这些分类及所有子分类的ID列表
     */
    List<Long> getCategoryIdsWithChildren(List<Long> categoryIds);
}
