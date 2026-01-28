package com.interview.push.controller;

import com.interview.push.entity.Question;
import com.interview.push.service.QuestionService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 公开访问控制器（不需要登录）
 */
@Controller
@RequestMapping("/view")
@RequiredArgsConstructor
public class PublicController {
    
    private final QuestionService questionService;
    
    /**
     * 公开查看题目页面
     */
    @GetMapping("/question/{id}")
    public String viewQuestion(@PathVariable Long id, Model model) {
        Question question = questionService.getQuestionWithContent(id);
        
        if (question == null) {
            model.addAttribute("error", "题目不存在");
            return "public/error";
        }
        
        // 增加查看次数
        questionService.incrementViewCount(id);
        
        model.addAttribute("question", question);
        return "public/question";
    }
    
    /**
     * 通过URL查看语雀文档
     */
    @GetMapping("/yuque")
    public String viewYuqueDoc(@RequestParam(required = false) String url, Model model) {
        // 参数校验
        if (url == null || url.trim().isEmpty()) {
            model.addAttribute("error", "缺少URL参数");
            return "public/error";
        }
        
        // 验证是否是语雀链接
        if (!url.contains("yuque.com")) {
            model.addAttribute("error", "不支持的链接格式，仅支持语雀文档");
            model.addAttribute("originalUrl", url);
            return "public/error";
        }
        
        var result = questionService.fetchYuqueDocContent(url);
        
        if (result == null || result.isEmpty()) {
            model.addAttribute("error", "无法获取文档内容");
            model.addAttribute("originalUrl", url);
            return "public/error";
        }
        
        model.addAttribute("id", result.get("id"));
        model.addAttribute("title", result.get("title"));
        model.addAttribute("content", result.get("content"));
        model.addAttribute("originalUrl", result.get("originalUrl"));
        
        return "public/question";
    }
}
