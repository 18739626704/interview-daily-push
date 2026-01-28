package com.interview.push.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.interview.push.common.Result;
import com.interview.push.entity.Question;
import com.interview.push.service.QuestionService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 题目控制器
 */
@RestController
@RequestMapping("/api/question")
@RequiredArgsConstructor
public class QuestionController {
    
    private final QuestionService questionService;
    
    /**
     * 分页查询
     */
    @GetMapping("/page")
    public Result<IPage<Question>> page(
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize,
            @RequestParam(required = false) Long sourceId,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String keyword) {
        IPage<Question> page = questionService.pageQuestions(pageNum, pageSize, sourceId, categoryId, keyword);
        return Result.success(page);
    }
    
    /**
     * 获取详情（包含内容，如果内容为空会尝试抓取）
     */
    @GetMapping("/{id}")
    public Result<Question> get(@PathVariable Long id) {
        Question question = questionService.getQuestionWithContent(id);
        if (question == null) {
            return Result.error("题目不存在");
        }
        questionService.incrementViewCount(id);
        return Result.success(question);
    }
    
    /**
     * 更新
     */
    @PutMapping
    public Result<Void> update(@RequestBody Question question) {
        questionService.updateById(question);
        return Result.success();
    }
    
    /**
     * 删除
     */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        questionService.removeById(id);
        return Result.success();
    }
    
    /**
     * 清除题目内容（用于重新抓取）
     */
    @PostMapping("/{id}/clear-content")
    public Result<String> clearContent(@PathVariable Long id) {
        Question question = questionService.getById(id);
        if (question == null) {
            return Result.error("题目不存在");
        }
        question.setContent(null);
        questionService.updateById(question);
        return Result.success("内容已清除，下次查看时将重新抓取");
    }
    
    /**
     * 获取语雀文档内容（用于内部链接跳转）
     */
    @GetMapping("/fetch-yuque")
    public Result<Map<String, String>> fetchYuqueDoc(@RequestParam String url) {
        Map<String, String> result = questionService.fetchYuqueDocContent(url);
        if (result == null || result.isEmpty()) {
            return Result.error("无法获取文档内容");
        }
        return Result.success(result);
    }
}
