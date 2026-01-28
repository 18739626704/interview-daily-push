package com.interview.push.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.interview.push.entity.EmailConfig;

import java.util.List;

/**
 * 邮件配置服务接口
 */
public interface EmailConfigService extends IService<EmailConfig> {
    
    /**
     * 获取当前启用的邮件配置（默认第一个）
     */
    EmailConfig getActiveConfig();
    
    /**
     * 获取所有启用的邮件配置
     */
    List<EmailConfig> getAllActiveConfigs();
    
    /**
     * 保存或更新配置
     */
    void saveConfig(EmailConfig config);
    
    /**
     * 发送测试邮件（使用默认配置）
     */
    boolean sendTestEmail(String toEmail);
    
    /**
     * 发送测试邮件（使用指定配置）
     */
    boolean sendTestEmail(String toEmail, Long configId);
    
    /**
     * 发送邮件（使用默认配置）
     */
    boolean sendEmail(String toEmail, String subject, String content);
    
    /**
     * 发送邮件（使用指定配置）
     */
    boolean sendEmail(String toEmail, String subject, String content, Long configId);
    
    /**
     * 检查SMTP是否已配置
     */
    boolean isConfigured();
}
