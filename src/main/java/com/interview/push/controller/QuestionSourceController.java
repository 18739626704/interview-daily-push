package com.interview.push.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.interview.push.common.Result;
import com.interview.push.entity.QuestionSource;
import com.interview.push.service.QuestionSourceService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 题库来源控制器
 */
@RestController
@RequestMapping("/api/source")
@RequiredArgsConstructor
public class QuestionSourceController {
    
    private final QuestionSourceService questionSourceService;
    
    /**
     * 分页查询
     */
    @GetMapping("/page")
    public Result<IPage<QuestionSource>> page(
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize) {
        IPage<QuestionSource> page = questionSourceService.page(
                new Page<>(pageNum, pageSize));
        return Result.success(page);
    }
    
    /**
     * 获取所有启用的来源
     */
    @GetMapping("/list")
    public Result<List<QuestionSource>> list() {
        return Result.success(questionSourceService.listEnabled());
    }
    
    /**
     * 获取详情
     */
    @GetMapping("/{id}")
    public Result<QuestionSource> get(@PathVariable Long id) {
        return Result.success(questionSourceService.getById(id));
    }
    
    /**
     * 添加
     */
    @PostMapping
    public Result<Void> add(@RequestBody QuestionSource source) {
        source.setSyncStatus(0);
        source.setStatus(1);
        questionSourceService.save(source);
        return Result.success();
    }
    
    /**
     * 更新
     */
    @PutMapping
    public Result<Void> update(@RequestBody QuestionSource source) {
        questionSourceService.updateById(source);
        return Result.success();
    }
    
    /**
     * 删除
     */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        questionSourceService.removeById(id);
        return Result.success();
    }
    
    /**
     * 同步题库
     */
    @PostMapping("/sync/{id}")
    public Result<String> sync(@PathVariable Long id) {
        questionSourceService.syncSource(id);
        return Result.success("同步任务已启动", null);
    }
}
