package com.interview.push.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.interview.push.common.Result;
import com.interview.push.entity.SysUser;
import com.interview.push.service.SysUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 认证控制器
 */
@Controller
@RequiredArgsConstructor
public class AuthController {
    
    private final SysUserService sysUserService;
    
    /**
     * 登录页面
     */
    @GetMapping({"/", "/login"})
    public String loginPage() {
        // 如果已登录，跳转到首页
        if (StpUtil.isLogin()) {
            return "redirect:/index";
        }
        return "login";
    }
    
    /**
     * 登录接口
     */
    @PostMapping("/api/login")
    @ResponseBody
    public Result<SysUser> login(@RequestParam String username, @RequestParam String password) {
        try {
            SysUser user = sysUserService.login(username, password);
            StpUtil.login(user.getId());
            return Result.success("登录成功", user);
        } catch (Exception e) {
            return Result.error(e.getMessage());
        }
    }
    
    /**
     * 退出登录
     */
    @GetMapping("/logout")
    public String logout() {
        StpUtil.logout();
        return "redirect:/login";
    }
    
    /**
     * 获取当前登录用户
     */
    @GetMapping("/api/current-user")
    @ResponseBody
    public Result<SysUser> currentUser() {
        Long userId = StpUtil.getLoginIdAsLong();
        SysUser user = sysUserService.getById(userId);
        user.setPassword(null);
        return Result.success(user);
    }
    
    /**
     * 更新用户邮箱
     */
    @PostMapping("/api/user/email")
    @ResponseBody
    public Result<Void> updateEmail(@RequestBody Map<String, String> params) {
        Long userId = StpUtil.getLoginIdAsLong();
        String email = params.get("email");
        
        SysUser user = sysUserService.getById(userId);
        user.setEmail(email);
        sysUserService.updateById(user);
        
        return Result.success();
    }
}
