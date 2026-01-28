package com.interview.push.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 应用配置
 */
@Data
@Component
@ConfigurationProperties(prefix = "app")
public class AppConfig {
    
    /**
     * 网站基础URL，用于邮件中的链接
     * 例如: http://localhost:8080 或 https://your-domain.com
     */
    private String baseUrl = "http://localhost:8080";
    
    /**
     * 获取完整的URL路径
     */
    public String getFullUrl(String path) {
        if (baseUrl == null || baseUrl.isEmpty()) {
            return path;
        }
        String base = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        String p = path.startsWith("/") ? path : "/" + path;
        return base + p;
    }
}
