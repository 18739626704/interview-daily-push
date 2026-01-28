package com.interview.push.controller;

import com.interview.push.common.Result;
import com.interview.push.entity.QuestionCategory;
import com.interview.push.service.QuestionCategoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 分类控制器
 */
@RestController
@RequestMapping("/api/category")
@RequiredArgsConstructor
public class QuestionCategoryController {
    
    private final QuestionCategoryService questionCategoryService;
    
    /**
     * 获取分类树
     */
    @GetMapping("/tree/{sourceId}")
    public Result<List<QuestionCategory>> tree(@PathVariable Long sourceId) {
        return Result.success(questionCategoryService.getTreeBySourceId(sourceId));
    }
    
    /**
     * 获取所有分类（带题目数量，扁平列表）
     */
    @GetMapping("/list")
    public Result<List<QuestionCategory>> list() {
        return Result.success(questionCategoryService.listWithQuestionCount());
    }
    
    /**
     * 获取所有分类（树形结构，带题目数量，包含子分类题目数）
     */
    @GetMapping("/tree")
    public Result<List<QuestionCategory>> tree() {
        return Result.success(questionCategoryService.getTreeWithQuestionCount());
    }
    
    /**
     * 获取详情
     */
    @GetMapping("/{id}")
    public Result<QuestionCategory> get(@PathVariable Long id) {
        return Result.success(questionCategoryService.getById(id));
    }
    
    /**
     * 更新
     */
    @PutMapping
    public Result<Void> update(@RequestBody QuestionCategory category) {
        questionCategoryService.updateById(category);
        return Result.success();
    }
    
    /**
     * 删除
     */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        questionCategoryService.removeById(id);
        return Result.success();
    }
}
