package com.interview.push.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.interview.push.entity.SysUser;
import com.interview.push.service.SysUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 页面控制器
 */
@Controller
@RequiredArgsConstructor
public class PageController {
    
    private final SysUserService sysUserService;
    
    /**
     * 首页/仪表盘
     */
    @GetMapping("/index")
    public String index(Model model) {
        addUserInfo(model);
        model.addAttribute("currentPage", "index");
        return "index";
    }
    
    /**
     * 题库来源管理页面
     */
    @GetMapping("/source")
    public String source(Model model) {
        addUserInfo(model);
        model.addAttribute("currentPage", "source");
        return "source";
    }
    
    /**
     * 分类管理页面
     */
    @GetMapping("/category")
    public String category(Model model) {
        addUserInfo(model);
        model.addAttribute("currentPage", "category");
        return "category";
    }
    
    /**
     * 题目管理页面
     */
    @GetMapping("/question")
    public String question(Model model) {
        addUserInfo(model);
        model.addAttribute("currentPage", "question");
        return "question";
    }
    
    /**
     * 题目推送页面
     */
    @GetMapping("/push")
    public String push(Model model) {
        addUserInfo(model);
        model.addAttribute("currentPage", "push");
        return "push";
    }
    
    /**
     * 推送配置页面
     */
    @GetMapping("/config")
    public String config(Model model) {
        addUserInfo(model);
        model.addAttribute("currentPage", "config");
        return "config";
    }
    
    /**
     * 系统设置页面
     */
    @GetMapping("/settings")
    public String settings(Model model) {
        addUserInfo(model);
        model.addAttribute("currentPage", "settings");
        return "settings";
    }
    
    /**
     * 添加用户信息到模型
     */
    private void addUserInfo(Model model) {
        Long userId = StpUtil.getLoginIdAsLong();
        SysUser user = sysUserService.getById(userId);
        model.addAttribute("user", user);
    }
}
