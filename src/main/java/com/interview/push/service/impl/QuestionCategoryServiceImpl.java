package com.interview.push.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.interview.push.entity.QuestionCategory;
import com.interview.push.mapper.QuestionCategoryMapper;
import com.interview.push.service.QuestionCategoryService;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 分类服务实现
 */
@Service
public class QuestionCategoryServiceImpl extends ServiceImpl<QuestionCategoryMapper, QuestionCategory> implements QuestionCategoryService {
    
    @Override
    public List<QuestionCategory> getTreeBySourceId(Long sourceId) {
        List<QuestionCategory> allCategories = list(new LambdaQueryWrapper<QuestionCategory>()
                .eq(QuestionCategory::getSourceId, sourceId)
                .eq(QuestionCategory::getStatus, 1)
                .orderByAsc(QuestionCategory::getSortOrder));
        
        return buildTree(allCategories);
    }
    
    @Override
    public List<QuestionCategory> listWithQuestionCount() {
        List<QuestionCategory> categories = list(new LambdaQueryWrapper<QuestionCategory>()
                .eq(QuestionCategory::getStatus, 1)
                .orderByAsc(QuestionCategory::getSortOrder));
        
        for (QuestionCategory category : categories) {
            Integer count = baseMapper.countQuestionsByCategoryId(category.getId());
            category.setQuestionCount(count);
        }
        
        return categories;
    }
    
    @Override
    public List<QuestionCategory> getTreeWithQuestionCount() {
        // 获取所有分类
        List<QuestionCategory> allCategories = list(new LambdaQueryWrapper<QuestionCategory>()
                .eq(QuestionCategory::getStatus, 1)
                .orderByAsc(QuestionCategory::getSortOrder));
        
        // 获取每个分类的直接题目数量
        Map<Long, Integer> directCountMap = new HashMap<>();
        for (QuestionCategory category : allCategories) {
            Integer count = baseMapper.countQuestionsByCategoryId(category.getId());
            directCountMap.put(category.getId(), count != null ? count : 0);
        }
        
        // 构建树
        Map<Long, List<QuestionCategory>> parentMap = allCategories.stream()
                .collect(Collectors.groupingBy(QuestionCategory::getParentId));
        
        List<QuestionCategory> roots = parentMap.getOrDefault(0L, new ArrayList<>());
        
        // 递归构建树并计算包含子分类的题目数量，同时设置完整路径
        for (QuestionCategory root : roots) {
            root.setFullPath(root.getName());
            buildChildrenWithCountAndPath(root, parentMap, directCountMap, root.getName());
        }
        
        return roots;
    }
    
    @Override
    public List<Long> getCategoryIdsWithChildren(Long categoryId) {
        if (categoryId == null || categoryId <= 0) {
            return Collections.emptyList();
        }
        return getCategoryIdsWithChildren(Collections.singletonList(categoryId));
    }
    
    @Override
    public List<Long> getCategoryIdsWithChildren(List<Long> categoryIds) {
        if (CollectionUtils.isEmpty(categoryIds)) {
            return Collections.emptyList();
        }
        
        // 获取所有分类
        List<QuestionCategory> allCategories = list(new LambdaQueryWrapper<QuestionCategory>()
                .eq(QuestionCategory::getStatus, 1));
        
        // 构建父子关系映射
        Map<Long, List<QuestionCategory>> parentMap = allCategories.stream()
                .collect(Collectors.groupingBy(QuestionCategory::getParentId));
        
        // 收集所有ID（包括子分类）
        Set<Long> resultIds = new HashSet<>(categoryIds);
        
        for (Long categoryId : categoryIds) {
            collectChildrenIds(categoryId, parentMap, resultIds);
        }
        
        return new ArrayList<>(resultIds);
    }
    
    /**
     * 递归收集子分类ID
     */
    private void collectChildrenIds(Long parentId, Map<Long, List<QuestionCategory>> parentMap, Set<Long> resultIds) {
        List<QuestionCategory> children = parentMap.get(parentId);
        if (children != null) {
            for (QuestionCategory child : children) {
                resultIds.add(child.getId());
                collectChildrenIds(child.getId(), parentMap, resultIds);
            }
        }
    }
    
    /**
     * 构建分类树
     */
    private List<QuestionCategory> buildTree(List<QuestionCategory> categories) {
        Map<Long, List<QuestionCategory>> parentMap = categories.stream()
                .collect(Collectors.groupingBy(QuestionCategory::getParentId));
        
        List<QuestionCategory> roots = parentMap.getOrDefault(0L, new ArrayList<>());
        
        for (QuestionCategory root : roots) {
            buildChildren(root, parentMap);
        }
        
        return roots;
    }
    
    /**
     * 递归构建子分类
     */
    private void buildChildren(QuestionCategory parent, Map<Long, List<QuestionCategory>> parentMap) {
        List<QuestionCategory> children = parentMap.getOrDefault(parent.getId(), new ArrayList<>());
        parent.setChildren(children);
        
        for (QuestionCategory child : children) {
            buildChildren(child, parentMap);
        }
    }
    
    /**
     * 递归构建子分类并计算题目数量（包含子分类），同时设置完整路径
     * @return 该分类及其所有子分类的题目总数
     */
    private int buildChildrenWithCountAndPath(QuestionCategory parent, Map<Long, List<QuestionCategory>> parentMap, 
                                              Map<Long, Integer> directCountMap, String parentPath) {
        List<QuestionCategory> children = parentMap.getOrDefault(parent.getId(), new ArrayList<>());
        parent.setChildren(children);
        
        // 该分类的直接题目数
        int totalCount = directCountMap.getOrDefault(parent.getId(), 0);
        
        // 加上所有子分类的题目数
        for (QuestionCategory child : children) {
            String childPath = parentPath + " / " + child.getName();
            child.setFullPath(childPath);
            totalCount += buildChildrenWithCountAndPath(child, parentMap, directCountMap, childPath);
        }
        
        parent.setQuestionCount(totalCount);
        return totalCount;
    }
}
