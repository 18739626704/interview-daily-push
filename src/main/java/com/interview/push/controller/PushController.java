package com.interview.push.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.interview.push.common.Result;
import com.interview.push.config.AppConfig;
import com.interview.push.entity.PushConfig;
import com.interview.push.entity.Question;
import com.interview.push.entity.SysUser;
import com.interview.push.service.EmailConfigService;
import com.interview.push.service.PushService;
import com.interview.push.service.QuestionService;
import com.interview.push.service.SysUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 推送控制器
 */
@RestController
@RequestMapping("/api/push")
@RequiredArgsConstructor
public class PushController {
    
    private final PushService pushService;
    private final QuestionService questionService;
    private final SysUserService sysUserService;
    private final EmailConfigService emailConfigService;
    private final AppConfig appConfig;
    
    /**
     * 获取推送配置
     */
    @GetMapping("/config")
    public Result<PushConfig> getConfig() {
        Long userId = StpUtil.getLoginIdAsLong();
        return Result.success(pushService.getConfig(userId));
    }
    
    /**
     * 保存推送配置
     */
    @PostMapping("/config")
    public Result<Void> saveConfig(@RequestBody PushConfig config) {
        Long userId = StpUtil.getLoginIdAsLong();
        config.setUserId(userId);
        pushService.saveConfig(config);
        return Result.success();
    }
    
    /**
     * 获取下一道题目
     */
    @GetMapping("/next")
    public Result<Question> next() {
        Long userId = StpUtil.getLoginIdAsLong();
        Question question = pushService.getNextQuestion(userId);
        if (question == null) {
            return Result.error("没有更多题目了，请先添加题库或调整推送配置");
        }
        return Result.success(question);
    }
    
    /**
     * 重置推送进度
     */
    @PostMapping("/reset")
    public Result<String> reset() {
        Long userId = StpUtil.getLoginIdAsLong();
        pushService.resetProgress(userId);
        return Result.success("推送进度已重置", null);
    }
    
    /**
     * 获取统计信息
     */
    @GetMapping("/stats")
    public Result<Map<String, Object>> stats() {
        Long userId = StpUtil.getLoginIdAsLong();
        PushConfig config = pushService.getConfig(userId);
        
        List<Long> sourceIds = parseIds(config.getSourceIds());
        List<Long> categoryIds = parseIds(config.getCategoryIds());
        
        long total = questionService.countByCondition(sourceIds, categoryIds);
        
        Map<String, Object> stats = new HashMap<>();
        stats.put("total", total);
        stats.put("currentIndex", config.getCurrentIndex() != null ? config.getCurrentIndex() : 0);
        stats.put("pushMode", config.getPushMode());
        
        return Result.success(stats);
    }
    
    /**
     * 立即推送当前题目到邮箱
     */
    @PostMapping("/send-now")
    public Result<String> sendNow(@RequestBody Map<String, Object> params) {
        Long questionId = params.get("questionId") != null ? 
                Long.valueOf(params.get("questionId").toString()) : null;
        String emails = (String) params.get("email"); // 可以是多个邮箱，逗号分隔
        Long smtpConfigId = params.get("smtpConfigId") != null ? 
                Long.valueOf(params.get("smtpConfigId").toString()) : null;
        
        if (questionId == null) {
            return Result.error("请指定要推送的题目");
        }
        
        // 如果没有指定邮箱，使用推送配置中的邮箱列表
        if (!StringUtils.hasText(emails)) {
            Long userId = StpUtil.getLoginIdAsLong();
            PushConfig config = pushService.getConfig(userId);
            if (StringUtils.hasText(config.getReceiveEmails())) {
                emails = config.getReceiveEmails();
            } else {
                // 兼容：使用用户邮箱
                SysUser user = sysUserService.getById(userId);
                emails = user.getEmail();
            }
        }
        
        if (!StringUtils.hasText(emails)) {
            return Result.error("请先配置接收邮箱");
        }
        
        // 获取题目
        Question question = questionService.getQuestionWithContent(questionId);
        if (question == null) {
            return Result.error("题目不存在");
        }
        
        // 构建邮件内容
        String subject = "【面试题推送】" + question.getTitle();
        String content = buildEmailContent(question);
        
        // 解析邮箱列表
        List<String> emailList = Arrays.stream(emails.split(","))
                .map(String::trim)
                .filter(StringUtils::hasText)
                .collect(Collectors.toList());
        
        if (emailList.isEmpty()) {
            return Result.error("请先配置接收邮箱");
        }
        
        // 向所有邮箱发送
        int successCount = 0;
        int failCount = 0;
        StringBuilder failEmails = new StringBuilder();
        
        for (String email : emailList) {
            try {
                boolean success = emailConfigService.sendEmail(email, subject, content, smtpConfigId);
                if (success) {
                    successCount++;
                } else {
                    failCount++;
                    if (failEmails.length() > 0) failEmails.append(", ");
                    failEmails.append(email);
                }
            } catch (Exception e) {
                failCount++;
                if (failEmails.length() > 0) failEmails.append(", ");
                failEmails.append(email);
            }
        }
        
        // 增加推送次数
        if (successCount > 0) {
            questionService.incrementPushCount(questionId);
        }
        
        // 返回结果
        if (failCount == 0) {
            return Result.success(String.format("推送成功，已发送到 %d 个邮箱", successCount));
        } else if (successCount == 0) {
            return Result.error("推送失败，请检查邮件配置");
        } else {
            return Result.success(String.format("部分成功：%d 个成功，%d 个失败（%s）", 
                    successCount, failCount, failEmails.toString()));
        }
    }
    
    /**
     * 构建邮件内容（移动端友好）
     * 添加内联style标签强制字体大小，对抗邮件客户端缩放
     */
    private String buildEmailContent(Question question) {
        String content = question.getContent() != null ? question.getContent() : "暂无详细内容";
        
        // 生成在线查看链接
        String viewUrl = appConfig.getFullUrl("/view/question/" + question.getId());
        
        // 使用表格布局，这是邮件中最可靠的布局方式
        return String.format("""
            <!DOCTYPE html>
            <html>
            <head>
                <meta charset="UTF-8">
                <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
                <title>面试题推送</title>
                <style type="text/css">
                    body, table, td, div, p, span { font-size: 18px !important; }
                    * { -webkit-text-size-adjust: 100%% !important; -ms-text-size-adjust: 100%% !important; }
                </style>
            </head>
            <body style="margin: 0; padding: 0; background-color: #f4f4f5; font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', 'PingFang SC', 'Hiragino Sans GB', 'Microsoft YaHei', sans-serif; font-size: 18px !important; -webkit-text-size-adjust: 100%% !important; -ms-text-size-adjust: 100%% !important;">
                <table role="presentation" width="100%%" cellspacing="0" cellpadding="0" border="0" style="background-color: #f4f4f5; font-size: 18px !important;">
                    <tr>
                        <td align="center" style="padding: 20px 10px; font-size: 18px !important;">
                            <table role="presentation" width="100%%" cellspacing="0" cellpadding="0" border="0" style="max-width: 680px; background-color: #ffffff; border-radius: 12px; overflow: hidden; box-shadow: 0 2px 8px rgba(0,0,0,0.08); font-size: 18px !important;">
                                <!-- 标题栏 -->
                                <tr>
                                    <td style="background: linear-gradient(135deg, #6366f1, #8b5cf6); padding: 28px 20px; text-align: center;">
                                        <h1 style="margin: 0; color: white; font-size: 22px !important; font-weight: 600;">面试题推送</h1>
                                    </td>
                                </tr>
                                
                                <!-- 题目标题 -->
                                <tr>
                                    <td style="padding: 24px 20px 12px 20px; font-size: 18px !important;">
                                        <h2 style="margin: 0; color: #1e293b; font-size: 20px !important; font-weight: 600; line-height: 1.5; word-wrap: break-word;">✅%s</h2>
                                    </td>
                                </tr>
                                
                                <!-- 来源信息 -->
                                <tr>
                                    <td style="padding: 0 20px 16px 20px;">
                                        <span style="display: inline-block; background: #f1f5f9; color: #64748b; padding: 6px 12px; border-radius: 4px; font-size: 14px !important; margin-right: 8px;">%s</span>
                                        <span style="display: inline-block; background: #ede9fe; color: #7c3aed; padding: 6px 12px; border-radius: 4px; font-size: 14px !important;">%s</span>
                                    </td>
                                </tr>
                                
                                <!-- 分隔线 -->
                                <tr>
                                    <td style="padding: 0 20px;">
                                        <hr style="border: none; border-top: 1px solid #e2e8f0; margin: 0;">
                                    </td>
                                </tr>
                                
                                <!-- 内容区域 -->
                                <tr>
                                    <td style="padding: 24px 20px; font-size: 18px !important;">
                                        <div style="color: #374151; font-size: 18px !important; line-height: 1.9; word-wrap: break-word; overflow-wrap: break-word;">
                                            %s
                                        </div>
                                    </td>
                                </tr>
                                
                                <!-- 在线查看按钮 -->
                                <tr>
                                    <td style="padding: 0 20px 24px 20px; text-align: center;">
                                        <a href="%s" style="display: inline-block; background: linear-gradient(135deg, #6366f1, #8b5cf6); color: white; padding: 14px 32px; border-radius: 8px; text-decoration: none; font-size: 16px !important; font-weight: 500;">在线查看</a>
                                    </td>
                                </tr>
                                
                                <!-- 页脚 -->
                                <tr>
                                    <td style="background: #f8fafc; padding: 16px 20px; text-align: center; border-top: 1px solid #e2e8f0;">
                                        <p style="margin: 0; color: #94a3b8; font-size: 14px !important;">此邮件由面试题库推送系统自动发送</p>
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
            question.getSourceName() != null ? escapeHtml(question.getSourceName()) : "未知来源",
            question.getCategoryName() != null ? escapeHtml(question.getCategoryName()) : "未分类",
            processContentForEmail(content, question.getId()),
            viewUrl
        );
    }
    
    
    /**
     * 处理内容，使其在邮件中显示更好
     */
    private String processContentForEmail(String content, Long questionId) {
        if (content == null) return "";
        
        // 将语雀链接转换为公开页面链接
        content = convertYuqueLinksForEmail(content);
        
        // 处理代码块 - 将换行符转换为<br>，确保邮件客户端正确显示
        content = processCodeBlocksForEmail(content);
        
        // 处理行内代码样式 - 字体稍小一点以区分
        content = content.replaceAll("<code([^>]*)>", 
            "<code style=\"background: #f1f5f9; color: #7c3aed; padding: 3px 8px; border-radius: 4px; font-size: 16px;\">");
        
        // 处理表格样式 - 使用更明显的边框，确保邮件客户端正确显示
        content = content.replaceAll("<table([^>]*)>", 
            "<table style=\"width: 100%; border-collapse: collapse; margin: 16px 0; font-size: 16px; border: 1px solid #d1d5db; table-layout: auto;\" cellpadding=\"0\" cellspacing=\"0\" border=\"1\"$1>");
        content = content.replaceAll("<tr([^>]*)>", 
            "<tr style=\"border: 1px solid #d1d5db;\"$1>");
        content = content.replaceAll("<th([^>]*)>", 
            "<th style=\"border: 1px solid #d1d5db; padding: 12px 14px; background-color: #f3f4f6; text-align: left; font-weight: 600; color: #374151; min-width: 60px; font-size: 16px;\"$1>");
        content = content.replaceAll("<td([^>]*)>", 
            "<td style=\"border: 1px solid #d1d5db; padding: 12px 14px; color: #4b5563; min-width: 60px; font-size: 16px;\"$1>");
        
        // 处理图片，限制最大宽度
        content = content.replaceAll("<img([^>]*)>", 
            "<img style=\"max-width: 100%; height: auto; border-radius: 8px; margin: 8px 0;\"$1>");
        
        // 处理链接颜色
        content = content.replaceAll("<a([^>]*)>", 
            "<a style=\"color: #6366f1; text-decoration: underline; font-size: 18px;\"$1>");
        
        // 处理标题
        content = content.replaceAll("<h1([^>]*)>", "<h1 style=\"font-size: 24px; font-weight: 600; color: #1e293b; margin: 20px 0 12px 0;\"$1>");
        content = content.replaceAll("<h2([^>]*)>", "<h2 style=\"font-size: 22px; font-weight: 600; color: #1e293b; margin: 18px 0 10px 0;\"$1>");
        content = content.replaceAll("<h3([^>]*)>", "<h3 style=\"font-size: 20px; font-weight: 600; color: #1e293b; margin: 16px 0 8px 0;\"$1>");
        
        // 处理段落
        content = content.replaceAll("<p([^>]*)>", "<p style=\"margin: 14px 0; line-height: 1.9; font-size: 18px;\"$1>");
        
        // 处理列表
        content = content.replaceAll("<ul([^>]*)>", "<ul style=\"margin: 14px 0; padding-left: 24px; font-size: 18px;\"$1>");
        content = content.replaceAll("<ol([^>]*)>", "<ol style=\"margin: 14px 0; padding-left: 24px; font-size: 18px;\"$1>");
        content = content.replaceAll("<li([^>]*)>", "<li style=\"margin: 8px 0; line-height: 1.9; font-size: 18px;\"$1>");
        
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
     * 将语雀链接转换为公开页面链接
     */
    private String convertYuqueLinksForEmail(String content) {
        if (content == null) return "";
        
        // 匹配语雀链接并转换为公开页面链接
        // 原链接: href="https://www.yuque.com/xxx/xxx/xxx"
        // 转换为: href="/view/yuque?url=https://www.yuque.com/xxx/xxx/xxx"
        java.util.regex.Pattern pattern = java.util.regex.Pattern.compile(
            "href=\"(https?://(?:www\\.)?yuque\\.com/[^\"]+)\"",
            java.util.regex.Pattern.CASE_INSENSITIVE
        );
        
        java.util.regex.Matcher matcher = pattern.matcher(content);
        StringBuffer sb = new StringBuffer();
        
        while (matcher.find()) {
            String yuqueUrl = matcher.group(1);
            try {
                String encodedUrl = java.net.URLEncoder.encode(yuqueUrl, "UTF-8");
                String replacement = "href=\"" + appConfig.getFullUrl("/view/yuque?url=" + encodedUrl) + "\"";
                matcher.appendReplacement(sb, replacement);
            } catch (Exception e) {
                // 如果编码失败，保持原链接
            }
        }
        matcher.appendTail(sb);
        
        return sb.toString();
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
    
    /**
     * 解析ID列表
     */
    private List<Long> parseIds(String ids) {
        if (!StringUtils.hasText(ids)) {
            return Collections.emptyList();
        }
        return Arrays.stream(ids.split(","))
                .filter(StringUtils::hasText)
                .map(String::trim)
                .map(Long::parseLong)
                .collect(Collectors.toList());
    }
}
