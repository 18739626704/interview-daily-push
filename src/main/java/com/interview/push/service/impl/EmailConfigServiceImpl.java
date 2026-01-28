package com.interview.push.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.interview.push.entity.EmailConfig;
import com.interview.push.mapper.EmailConfigMapper;
import com.interview.push.service.EmailConfigService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import javax.mail.*;
import javax.mail.internet.InternetAddress;
import javax.mail.internet.MimeMessage;
import java.util.List;
import java.util.Properties;

/**
 * 邮件配置服务实现
 */
@Slf4j
@Service
public class EmailConfigServiceImpl extends ServiceImpl<EmailConfigMapper, EmailConfig> implements EmailConfigService {
    
    @Override
    public EmailConfig getActiveConfig() {
        return getOne(new LambdaQueryWrapper<EmailConfig>()
                .eq(EmailConfig::getStatus, 1)
                .last("LIMIT 1"));
    }
    
    @Override
    public List<EmailConfig> getAllActiveConfigs() {
        return list(new LambdaQueryWrapper<EmailConfig>()
                .eq(EmailConfig::getStatus, 1)
                .orderByDesc(EmailConfig::getId));
    }
    
    @Override
    public void saveConfig(EmailConfig config) {
        if (config.getId() != null) {
            updateById(config);
        } else {
            // 新配置默认启用
            config.setStatus(1);
            save(config);
        }
    }
    
    @Override
    public boolean sendTestEmail(String toEmail) {
        return sendTestEmail(toEmail, null);
    }
    
    @Override
    public boolean sendTestEmail(String toEmail, Long configId) {
        EmailConfig config = configId != null ? getById(configId) : getActiveConfig();
        if (config == null) {
            log.warn("未配置SMTP服务器");
            throw new RuntimeException("未配置SMTP服务器");
        }
        
        String configName = StringUtils.hasText(config.getConfigName()) ? config.getConfigName() : config.getSmtpUser();
        String subject = "【面试题库推送系统】测试邮件";
        // 使用移动端友好的邮件模板
        String content = String.format("""
            <!DOCTYPE html>
            <html>
            <head>
                <meta charset="UTF-8">
                <meta name="viewport" content="width=device-width, initial-scale=1.0">
            </head>
            <body style="margin: 0; padding: 0; background-color: #f4f4f5; font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', 'PingFang SC', 'Microsoft YaHei', sans-serif;">
                <table role="presentation" width="100%%" cellspacing="0" cellpadding="0" border="0" style="background-color: #f4f4f5;">
                    <tr>
                        <td align="center" style="padding: 30px 15px;">
                            <table role="presentation" width="100%%" cellspacing="0" cellpadding="0" border="0" style="max-width: 500px; background-color: #ffffff; border-radius: 16px; overflow: hidden; box-shadow: 0 4px 12px rgba(0,0,0,0.1);">
                                <!-- 顶部装饰 -->
                                <tr>
                                    <td style="background: linear-gradient(135deg, #6366f1, #8b5cf6); padding: 30px 20px; text-align: center;">
                                        <div style="font-size: 48px; margin-bottom: 10px;">✉️</div>
                                        <h1 style="margin: 0; color: white; font-size: 20px; font-weight: 600;">测试邮件</h1>
                                    </td>
                                </tr>
                                
                                <!-- 内容 -->
                                <tr>
                                    <td style="padding: 30px 25px;">
                                        <div style="text-align: center;">
                                            <div style="display: inline-block; background: #dcfce7; color: #16a34a; padding: 8px 16px; border-radius: 20px; font-size: 14px; font-weight: 500; margin-bottom: 20px;">
                                                ✓ 配置成功
                                            </div>
                                        </div>
                                        <p style="margin: 0 0 15px 0; color: #374151; font-size: 16px; line-height: 1.6; text-align: center;">
                                            恭喜！您的邮件配置已成功。
                                        </p>
                                        <p style="margin: 0 0 20px 0; color: #6b7280; font-size: 14px; line-height: 1.6; text-align: center;">
                                            这是一封来自<strong style="color: #6366f1;">面试题库推送系统</strong>的测试邮件。
                                        </p>
                                        <div style="background: #f8fafc; border-radius: 8px; padding: 12px 16px; text-align: center;">
                                            <span style="color: #64748b; font-size: 13px;">发送配置：</span>
                                            <span style="color: #1e293b; font-size: 13px; font-weight: 500;">%s</span>
                                        </div>
                                    </td>
                                </tr>
                                
                                <!-- 页脚 -->
                                <tr>
                                    <td style="background: #f8fafc; padding: 20px; text-align: center; border-top: 1px solid #e5e7eb;">
                                        <p style="margin: 0; color: #9ca3af; font-size: 12px;">此邮件由系统自动发送，请勿回复</p>
                                    </td>
                                </tr>
                            </table>
                        </td>
                    </tr>
                </table>
            </body>
            </html>
            """, configName);
        
        return sendEmailWithConfig(toEmail, subject, content, config);
    }
    
    @Override
    public boolean sendEmail(String toEmail, String subject, String content) {
        return sendEmail(toEmail, subject, content, null);
    }
    
    @Override
    public boolean sendEmail(String toEmail, String subject, String content, Long configId) {
        EmailConfig config = configId != null ? getById(configId) : getActiveConfig();
        if (config == null) {
            log.error("未配置SMTP服务器，无法发送邮件");
            return false;
        }
        
        try {
            return sendEmailWithConfig(toEmail, subject, content, config);
        } catch (Exception e) {
            log.error("邮件发送失败: to={}, error={}", toEmail, e.getMessage());
            return false;
        }
    }
    
    /**
     * 使用指定配置发送邮件（抛出详细异常）
     */
    private boolean sendEmailWithConfig(String toEmail, String subject, String content, EmailConfig config) {
        if (!StringUtils.hasText(toEmail)) {
            throw new RuntimeException("收件人邮箱为空");
        }
        
        try {
            Properties props = new Properties();
            props.put("mail.smtp.host", config.getSmtpHost());
            props.put("mail.smtp.port", String.valueOf(config.getSmtpPort()));
            props.put("mail.smtp.auth", "true");
            
            if (Boolean.TRUE.equals(config.getUseSsl())) {
                props.put("mail.smtp.ssl.enable", "true");
                props.put("mail.smtp.socketFactory.class", "javax.net.ssl.SSLSocketFactory");
                props.put("mail.smtp.socketFactory.port", String.valueOf(config.getSmtpPort()));
            } else {
                props.put("mail.smtp.starttls.enable", "true");
            }
            
            // 创建会话
            Session session = Session.getInstance(props, new Authenticator() {
                @Override
                protected PasswordAuthentication getPasswordAuthentication() {
                    return new PasswordAuthentication(config.getSmtpUser(), config.getSmtpPass());
                }
            });
            
            // 创建邮件
            MimeMessage message = new MimeMessage(session);
            
            // 发件人
            String senderName = StringUtils.hasText(config.getSenderName()) ? 
                    config.getSenderName() : "面试题库推送系统";
            message.setFrom(new InternetAddress(config.getSmtpUser(), senderName, "UTF-8"));
            
            // 收件人
            message.setRecipient(Message.RecipientType.TO, new InternetAddress(toEmail));
            
            // 主题
            message.setSubject(subject, "UTF-8");
            
            // 内容（HTML格式）
            message.setContent(content, "text/html;charset=UTF-8");
            
            // 发送
            Transport.send(message);
            
            log.info("邮件发送成功: to={}, subject={}, config={}", toEmail, subject, config.getSmtpUser());
            return true;
            
        } catch (AuthenticationFailedException e) {
            log.error("邮件认证失败: {}", e.getMessage());
            String errorMsg = e.getMessage();
            if (errorMsg != null && errorMsg.contains("no permission")) {
                throw new RuntimeException("认证失败：请使用邮箱的SMTP授权码，而不是登录密码。163/QQ等邮箱需要在邮箱设置中开启SMTP服务并获取授权码。");
            }
            throw new RuntimeException("认证失败：用户名或密码错误，请检查SMTP配置");
        } catch (MessagingException e) {
            log.error("邮件发送失败: {}", e.getMessage());
            throw new RuntimeException("邮件发送失败：" + e.getMessage());
        } catch (Exception e) {
            log.error("邮件发送失败: {}", e.getMessage(), e);
            throw new RuntimeException("邮件发送失败：" + e.getMessage());
        }
    }
    
    @Override
    public boolean isConfigured() {
        EmailConfig config = getActiveConfig();
        return config != null && 
               StringUtils.hasText(config.getSmtpHost()) && 
               StringUtils.hasText(config.getSmtpUser()) && 
               StringUtils.hasText(config.getSmtpPass());
    }
}
