package com.interview.push.controller;

import com.interview.push.common.Result;
import com.interview.push.entity.EmailConfig;
import com.interview.push.service.EmailConfigService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 邮件配置控制器
 */
@RestController
@RequestMapping("/api/email-config")
@RequiredArgsConstructor
public class EmailConfigController {
    
    private final EmailConfigService emailConfigService;
    
    /**
     * 获取当前配置（默认第一个）
     */
    @GetMapping
    public Result<EmailConfig> getConfig() {
        EmailConfig config = emailConfigService.getActiveConfig();
        if (config != null) {
            // 隐藏密码
            config.setSmtpPass("******");
        }
        return Result.success(config);
    }
    
    /**
     * 获取所有启用的配置
     */
    @GetMapping("/list")
    public Result<List<EmailConfig>> listConfigs() {
        List<EmailConfig> configs = emailConfigService.getAllActiveConfigs();
        // 隐藏密码
        configs.forEach(c -> c.setSmtpPass("******"));
        return Result.success(configs);
    }
    
    /**
     * 获取指定配置
     */
    @GetMapping("/{id}")
    public Result<EmailConfig> getConfigById(@PathVariable Long id) {
        EmailConfig config = emailConfigService.getById(id);
        if (config != null) {
            config.setSmtpPass("******");
        }
        return Result.success(config);
    }
    
    /**
     * 保存配置
     */
    @PostMapping
    public Result<String> saveConfig(@RequestBody EmailConfig config) {
        // 如果密码是******，说明没有修改，需要保留原密码
        if ("******".equals(config.getSmtpPass()) && config.getId() != null) {
            EmailConfig existing = emailConfigService.getById(config.getId());
            if (existing != null) {
                config.setSmtpPass(existing.getSmtpPass());
            }
        }
        emailConfigService.saveConfig(config);
        return Result.success("保存成功");
    }
    
    /**
     * 删除配置
     */
    @DeleteMapping("/{id}")
    public Result<String> deleteConfig(@PathVariable Long id) {
        emailConfigService.removeById(id);
        return Result.success("删除成功");
    }
    
    /**
     * 发送测试邮件
     */
    @PostMapping("/test")
    public Result<String> sendTestEmail(@RequestParam String toEmail, 
                                        @RequestParam(required = false) Long configId) {
        if (!emailConfigService.isConfigured() && configId == null) {
            return Result.error("请先配置SMTP服务器");
        }
        
        try {
            boolean success = emailConfigService.sendTestEmail(toEmail, configId);
            if (success) {
                return Result.success("测试邮件发送成功，请检查收件箱");
            } else {
                return Result.error("邮件发送失败，请检查SMTP配置");
            }
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }
    
    /**
     * 检查是否已配置
     */
    @GetMapping("/check")
    public Result<Boolean> checkConfigured() {
        return Result.success(emailConfigService.isConfigured());
    }
}
