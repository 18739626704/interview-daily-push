package com.interview.push.scheduler;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.interview.push.config.AppConfig;
import com.interview.push.entity.PushConfig;
import com.interview.push.entity.Question;
import com.interview.push.mapper.PushConfigMapper;
import com.interview.push.service.EmailConfigService;
import com.interview.push.service.PushService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;

/**
 * 邮件定时推送调度器
 * 每分钟检查一次是否需要推送
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class EmailPushScheduler {
    
    private final PushConfigMapper pushConfigMapper;
    private final PushService pushService;
    private final EmailConfigService emailConfigService;
    private final AppConfig appConfig;
    
    /**
     * 每分钟执行一次，检查是否有需要推送的任务
     */
    @Scheduled(cron = "0 * * * * ?")
    public void checkAndPush() {
        // 获取当前时间（精确到分钟）
        String currentTime = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"));
        DayOfWeek dayOfWeek = LocalDate.now().getDayOfWeek();
        boolean isWeekend = dayOfWeek == DayOfWeek.SATURDAY || dayOfWeek == DayOfWeek.SUNDAY;
        
        log.debug("定时推送检查: 当前时间={}, 星期={}, 是否周末={}", currentTime, dayOfWeek, isWeekend);
        
        // 查询所有启用了邮件推送的配置
        List<PushConfig> configs = pushConfigMapper.selectList(
                new LambdaQueryWrapper<PushConfig>()
                        .eq(PushConfig::getEmailEnabled, 1)
        );
        
        for (PushConfig config : configs) {
            try {
                // 检查是否应该在今天推送
                if (!shouldPushToday(config, isWeekend)) {
                    log.debug("用户 {} 今天不需要推送 (pushDayType={}, isWeekend={})", 
                            config.getUserId(), config.getPushDayType(), isWeekend);
                    continue;
                }
                
                // 检查当前时间是否在推送时间点
                if (!isTimeToSend(config, currentTime)) {
                    log.debug("用户 {} 当前时间不是推送时间点 (配置时间={}, 当前时间={})", 
                            config.getUserId(), config.getPushTimes(), currentTime);
                    continue;
                }
                
                // 检查是否有接收邮箱
                if (!StringUtils.hasText(config.getReceiveEmails())) {
                    log.warn("用户 {} 未配置接收邮箱，跳过推送", config.getUserId());
                    continue;
                }
                
                log.info("用户 {} 满足推送条件，开始推送 (时间={}, 邮箱={})", 
                        config.getUserId(), currentTime, config.getReceiveEmails());
                
                // 执行推送
                executePush(config);
                
            } catch (Exception e) {
                log.error("处理用户 {} 的推送任务失败: {}", config.getUserId(), e.getMessage(), e);
            }
        }
    }
    
    /**
     * 检查今天是否应该推送
     */
    private boolean shouldPushToday(PushConfig config, boolean isWeekend) {
        String pushDayType = config.getPushDayType();
        if (!StringUtils.hasText(pushDayType) || "everyday".equals(pushDayType)) {
            return true;
        }
        if ("workday".equals(pushDayType)) {
            return !isWeekend;
        }
        if ("weekend".equals(pushDayType)) {
            return isWeekend;
        }
        return true;
    }
    
    /**
     * 检查当前时间是否是推送时间点
     */
    private boolean isTimeToSend(PushConfig config, String currentTime) {
        String pushTimes = config.getPushTimes();
        if (!StringUtils.hasText(pushTimes)) {
            return false;
        }
        
        return Arrays.stream(pushTimes.split(","))
                .map(String::trim)
                .map(this::normalizeTime) // 标准化时间格式
                .anyMatch(time -> time.equals(currentTime));
    }
    
    /**
     * 标准化时间格式为 HH:mm
     * 例如: "9:00" -> "09:00", "1:46" -> "01:46"
     */
    private String normalizeTime(String time) {
        if (!StringUtils.hasText(time)) {
            return time;
        }
        String[] parts = time.split(":");
        if (parts.length == 2) {
            try {
                int hour = Integer.parseInt(parts[0].trim());
                int minute = Integer.parseInt(parts[1].trim());
                return String.format("%02d:%02d", hour, minute);
            } catch (NumberFormatException e) {
                return time;
            }
        }
        return time;
    }
    
    /**
     * 执行推送任务
     */
    private void executePush(PushConfig config) {
        Long userId = config.getUserId();
        int dailyCount = config.getDailyCount() != null ? config.getDailyCount() : 1;
        
        log.info("开始为用户 {} 执行定时推送，推送数量: {}", userId, dailyCount);
        
        // 获取邮箱列表
        List<String> emails = Arrays.stream(config.getReceiveEmails().split(","))
                .map(String::trim)
                .filter(StringUtils::hasText)
                .toList();
        
        if (emails.isEmpty()) {
            log.warn("用户 {} 的邮箱列表为空", userId);
            return;
        }
        
        // 获取题目并发送
        StringBuilder emailContent = new StringBuilder();
        int successCount = 0;
        
        for (int i = 0; i < dailyCount; i++) {
            Question question = pushService.getNextQuestion(userId);
            if (question == null) {
                log.warn("用户 {} 没有可推送的题目", userId);
                break;
            }
            
            if (dailyCount == 1) {
                // 单题推送
                String subject = "【面试题推送】" + question.getTitle();
                String content = buildEmailContent(question);
                
                for (String email : emails) {
                    try {
                        boolean sent = emailConfigService.sendEmail(email, subject, content, config.getSmtpConfigId());
                        if (sent) {
                            successCount++;
                            log.info("推送成功: 用户={}, 邮箱={}, 题目={}", userId, email, question.getTitle());
                        }
                    } catch (Exception e) {
                        log.error("推送失败: 用户={}, 邮箱={}, 错误={}", userId, email, e.getMessage());
                    }
                }
            } else {
                // 多题合并推送
                emailContent.append(buildQuestionSection(question, i + 1));
            }
        }
        
        // 多题合并发送
        if (dailyCount > 1 && emailContent.length() > 0) {
            String subject = String.format("【面试题推送】今日 %d 道面试题", dailyCount);
            String content = buildMultiQuestionEmail(emailContent.toString(), dailyCount);
            
            for (String email : emails) {
                try {
                    boolean sent = emailConfigService.sendEmail(email, subject, content, config.getSmtpConfigId());
                    if (sent) {
                        successCount++;
                        log.info("批量推送成功: 用户={}, 邮箱={}, 题目数={}", userId, email, dailyCount);
                    }
                } catch (Exception e) {
                    log.error("批量推送失败: 用户={}, 邮箱={}, 错误={}", userId, email, e.getMessage());
                }
            }
        }
        
        log.info("用户 {} 推送完成，成功发送 {} 封邮件", userId, successCount);
    }
    
    /**
     * 构建单题邮件内容
     * 添加内联style标签强制字体大小，对抗邮件客户端缩放
     */
    private String buildEmailContent(Question question) {
        String content = question.getContent() != null ? question.getContent() : "暂无详细内容";
        content = processContentForEmail(content);
        
        // 生成在线查看链接
        String viewUrl = appConfig.getFullUrl("/view/question/" + question.getId());
        
        return String.format("""
            <!DOCTYPE html>
            <html>
            <head>
                <meta charset="UTF-8">
                <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
                <style type="text/css">
                    body, table, td, div, p, span { font-size: 18px !important; }
                    * { -webkit-text-size-adjust: 100%% !important; -ms-text-size-adjust: 100%% !important; }
                </style>
            </head>
            <body style="margin: 0; padding: 0; background-color: #f4f4f5; font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', 'PingFang SC', 'Microsoft YaHei', sans-serif; font-size: 18px !important; -webkit-text-size-adjust: 100%% !important; -ms-text-size-adjust: 100%% !important;">
                <table role="presentation" width="100%%" cellspacing="0" cellpadding="0" border="0" style="background-color: #f4f4f5; font-size: 18px !important;">
                    <tr>
                        <td align="center" style="padding: 20px 10px; font-size: 18px !important;">
                            <table role="presentation" width="100%%" cellspacing="0" cellpadding="0" border="0" style="max-width: 650px; background-color: #ffffff; border-radius: 12px; overflow: hidden; box-shadow: 0 2px 8px rgba(0,0,0,0.1); font-size: 18px !important;">
                                <tr>
                                    <td style="background: linear-gradient(135deg, #6366f1, #8b5cf6); padding: 28px 20px; text-align: center;">
                                        <h1 style="margin: 0; color: white; font-size: 22px !important; font-weight: 600; line-height: 1.4;">面试题推送</h1>
                                    </td>
                                </tr>
                                <tr>
                                    <td style="padding: 24px 20px; font-size: 18px !important;">
                                        <h2 style="margin: 0 0 20px 0; color: #1e293b; font-size: 20px !important; font-weight: 600; line-height: 1.4;">✅%s</h2>
                                        <div style="color: #374151; font-size: 18px !important; line-height: 1.9;">%s</div>
                                    </td>
                                </tr>
                                <tr>
                                    <td style="padding: 0 20px 24px 20px; text-align: center;">
                                        <a href="%s" style="display: inline-block; background: linear-gradient(135deg, #6366f1, #8b5cf6); color: white; padding: 14px 32px; border-radius: 8px; text-decoration: none; font-size: 16px !important; font-weight: 500;">在线查看</a>
                                    </td>
                                </tr>
                                <tr>
                                    <td style="background: #f8fafc; padding: 16px 20px; text-align: center; border-top: 1px solid #e5e7eb;">
                                        <p style="margin: 0; color: #9ca3af; font-size: 14px !important;">此邮件由面试题库推送系统自动发送</p>
                                    </td>
                                </tr>
                            </table>
                        </td>
                    </tr>
                </table>
            </body>
            </html>
            """,
                escapeHtml(question.getTitle()),
                content,
                viewUrl
        );
    }
    
    /**
     * 构建多题中的单题部分
     * 改为序号在标题前面的布局，避免内容偏右
     */
    private String buildQuestionSection(Question question, int index) {
        String content = question.getContent() != null ? question.getContent() : "暂无详细内容";
        content = processContentForEmail(content);
        
        // 生成在线查看链接
        String viewUrl = appConfig.getFullUrl("/view/question/" + question.getId());
        
        return String.format("""
            <tr>
                <td style="padding: 24px 20px; border-bottom: 2px solid #e5e7eb;">
                    <!-- 标题行：序号+标题 -->
                    <div style="margin-bottom: 16px;">
                        <span style="display: inline-block; background: linear-gradient(135deg, #6366f1, #8b5cf6); color: white; width: 28px; height: 28px; border-radius: 50%%; text-align: center; line-height: 28px; font-size: 16px; font-weight: 600; vertical-align: middle; margin-right: 10px;">%d</span>
                        <span style="color: #1e293b; font-size: 20px; font-weight: 600; line-height: 1.4; vertical-align: middle;">%s</span>
                    </div>
                    <!-- 内容区域 -->
                    <div style="color: #374151; font-size: 18px; line-height: 1.9;">%s</div>
                    <!-- 按钮 -->
                    <div style="margin-top: 20px;">
                        <a href="%s" style="display: inline-block; background: linear-gradient(135deg, #6366f1, #8b5cf6); color: white; padding: 12px 24px; border-radius: 6px; text-decoration: none; font-size: 16px; font-weight: 500;">在线查看</a>
                    </div>
                </td>
            </tr>
            """,
                index,
                escapeHtml(question.getTitle()),
                content,
                viewUrl
        );
    }
    
    /**
     * 构建多题邮件
     * 添加内联style标签强制字体大小，对抗邮件客户端缩放
     */
    private String buildMultiQuestionEmail(String questionsHtml, int count) {
        return String.format("""
            <!DOCTYPE html>
            <html>
            <head>
                <meta charset="UTF-8">
                <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
                <style type="text/css">
                    body, table, td, div, p, span { font-size: 18px !important; }
                    * { -webkit-text-size-adjust: 100%% !important; -ms-text-size-adjust: 100%% !important; }
                </style>
            </head>
            <body style="margin: 0; padding: 0; background-color: #f4f4f5; font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', 'PingFang SC', 'Microsoft YaHei', sans-serif; font-size: 18px !important; -webkit-text-size-adjust: 100%% !important; -ms-text-size-adjust: 100%% !important;">
                <table role="presentation" width="100%%" cellspacing="0" cellpadding="0" border="0" style="background-color: #f4f4f5; font-size: 18px !important;">
                    <tr>
                        <td align="center" style="padding: 20px 10px; font-size: 18px !important;">
                            <table role="presentation" width="100%%" cellspacing="0" cellpadding="0" border="0" style="max-width: 680px; background-color: #ffffff; border-radius: 12px; overflow: hidden; box-shadow: 0 2px 8px rgba(0,0,0,0.1); font-size: 18px !important;">
                                <tr>
                                    <td style="background: linear-gradient(135deg, #6366f1, #8b5cf6); padding: 28px 20px; text-align: center;">
                                        <h1 style="margin: 0; color: white; font-size: 24px !important; font-weight: 600;">今日面试题推送</h1>
                                        <p style="margin: 10px 0 0 0; color: rgba(255,255,255,0.9); font-size: 18px !important;">共 %d 道题目</p>
                                    </td>
                                </tr>
                                %s
                                <tr>
                                    <td style="background: #f8fafc; padding: 16px 20px; text-align: center; border-top: 1px solid #e5e7eb;">
                                        <p style="margin: 0; color: #9ca3af; font-size: 14px !important;">此邮件由面试题库推送系统自动发送</p>
                                    </td>
                                </tr>
                            </table>
                        </td>
                    </tr>
                </table>
            </body>
            </html>
            """, count, questionsHtml);
    }
    
    /**
     * 处理内容，使其在邮件中显示更好
     */
    private String processContentForEmail(String content) {
        if (content == null) return "";
        
        // 处理代码块 - 将换行符转换为<br>，确保邮件客户端正确显示
        content = processCodeBlocksForEmail(content);
        
        // 处理行内代码样式 - 字体稍小一点以区分
        content = content.replaceAll("<code([^>]*)>(?!.*</pre>)", 
            "<code style=\"background: #f1f5f9; color: #7c3aed; padding: 3px 8px; border-radius: 4px; font-size: 16px;\">");
        
        // 处理表格样式 - 使用更明显的边框，确保邮件客户端正确显示
        content = content.replaceAll("<table([^>]*)>", 
            "<table style=\"width: 100%%; border-collapse: collapse; margin: 16px 0; font-size: 16px; border: 1px solid #d1d5db; table-layout: auto;\" cellpadding=\"0\" cellspacing=\"0\" border=\"1\"$1>");
        content = content.replaceAll("<tr([^>]*)>", 
            "<tr style=\"border: 1px solid #d1d5db;\"$1>");
        content = content.replaceAll("<th([^>]*)>", 
            "<th style=\"border: 1px solid #d1d5db; padding: 12px 14px; background-color: #f3f4f6; text-align: left; font-weight: 600; color: #374151; min-width: 60px; font-size: 16px;\"$1>");
        content = content.replaceAll("<td([^>]*)>", 
            "<td style=\"border: 1px solid #d1d5db; padding: 12px 14px; color: #4b5563; min-width: 60px; font-size: 16px;\"$1>");
        
        // 处理图片，限制最大宽度
        content = content.replaceAll("<img([^>]*)>", 
            "<img style=\"max-width: 100%%; height: auto; border-radius: 8px; margin: 8px 0;\"$1>");
        
        // 处理链接颜色
        content = content.replaceAll("<a([^>]*)>", 
            "<a style=\"color: #6366f1; text-decoration: underline; font-size: 18px;\"$1>");
        
        // 处理段落间距
        content = content.replaceAll("<p([^>]*)>", 
            "<p style=\"margin: 14px 0; line-height: 1.9; font-size: 18px;\"$1>");
        
        // 处理标题
        content = content.replaceAll("<h1([^>]*)>", 
            "<h1 style=\"font-size: 24px; font-weight: 600; color: #1e293b; margin: 20px 0 12px 0;\"$1>");
        content = content.replaceAll("<h2([^>]*)>", 
            "<h2 style=\"font-size: 22px; font-weight: 600; color: #1e293b; margin: 18px 0 10px 0;\"$1>");
        content = content.replaceAll("<h3([^>]*)>", 
            "<h3 style=\"font-size: 20px; font-weight: 600; color: #1e293b; margin: 16px 0 8px 0;\"$1>");
        
        // 处理列表
        content = content.replaceAll("<ul([^>]*)>", 
            "<ul style=\"margin: 14px 0; padding-left: 24px; font-size: 18px;\"$1>");
        content = content.replaceAll("<ol([^>]*)>", 
            "<ol style=\"margin: 14px 0; padding-left: 24px; font-size: 18px;\"$1>");
        content = content.replaceAll("<li([^>]*)>", 
            "<li style=\"margin: 8px 0; line-height: 1.9; font-size: 18px;\"$1>");
        
        // 处理引用块
        content = content.replaceAll("<blockquote([^>]*)>", 
            "<blockquote style=\"margin: 16px 0; padding: 14px 18px; border-left: 4px solid #6366f1; background: #f8fafc; color: #475569; font-size: 18px;\"$1>");
        
        // 清理空的表格行（只包含空单元格的行）
        content = cleanEmptyTableRows(content);
        
        return content;
    }
    
    /**
     * 清理表格中的空行（只包含空单元格的行）
     */
    private String cleanEmptyTableRows(String content) {
        if (content == null) return "";
        
        // 匹配只包含空th的表头行：<tr><th></th><th></th>...</tr>
        content = content.replaceAll("<tr[^>]*>\\s*(<th[^>]*>\\s*</th>\\s*)+</tr>", "");
        
        // 匹配只包含空td的数据行
        content = content.replaceAll("<tr[^>]*>\\s*(<td[^>]*>\\s*</td>\\s*)+</tr>", "");
        
        return content;
    }
    
    /**
     * 处理代码块，确保在邮件中正确显示
     * 多行代码：保留换行格式
     * 单行代码：允许横向滚动，不强制换行
     */
    private String processCodeBlocksForEmail(String content) {
        if (content == null) return "";
        
        // 使用正则匹配 <pre> 标签内容
        java.util.regex.Pattern prePattern = java.util.regex.Pattern.compile(
            "(<pre[^>]*>)(.*?)(</pre>)", 
            java.util.regex.Pattern.DOTALL
        );
        java.util.regex.Matcher matcher = prePattern.matcher(content);
        StringBuffer sb = new StringBuffer();
        
        while (matcher.find()) {
            String preContent = matcher.group(2);
            
            // 去除首尾空白
            preContent = preContent.trim();
            
            // 检查是否是多行代码（包含实际换行）
            boolean isMultiLine = preContent.contains("\n");
            
            String preStyle;
            if (isMultiLine) {
                // 多行代码：将换行符转换为 <br>，保留缩进
                preContent = preContent.replace("\n", "<br>");
                preContent = preContent.replace("  ", "&nbsp;&nbsp;");
                preStyle = "background: #1e293b; color: #e2e8f0; padding: 16px; border-radius: 8px; font-size: 14px; line-height: 1.6; margin: 12px 0; font-family: Consolas, Monaco, 'Courier New', monospace;";
            } else {
                // 单行代码：不换行，允许滚动
                preContent = preContent.replace("  ", "&nbsp;&nbsp;");
                preStyle = "background: #1e293b; color: #e2e8f0; padding: 16px; border-radius: 8px; font-size: 14px; line-height: 1.6; margin: 12px 0; font-family: Consolas, Monaco, 'Courier New', monospace; white-space: nowrap; overflow-x: auto;";
            }
            
            String replacement = "<pre style=\"" + preStyle + "\">" + preContent + "</pre>";
            matcher.appendReplacement(sb, java.util.regex.Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(sb);
        
        return sb.toString();
    }
    
    /**
     * HTML转义
     */
    private String escapeHtml(String text) {
        if (text == null) return "";
        return text.replace("&", "&amp;")
                   .replace("<", "&lt;")
                   .replace(">", "&gt;")
                   .replace("\"", "&quot;");
    }
}
