package com.interview.push.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 邮件配置实体
 */
@Data
@TableName("email_config")
public class EmailConfig {
    
    @TableId(type = IdType.AUTO)
    private Long id;
    
    /**
     * 配置名称（方便区分多个配置）
     */
    private String configName;
    
    /**
     * SMTP服务器地址
     */
    private String smtpHost;
    
    /**
     * SMTP端口
     */
    private Integer smtpPort;
    
    /**
     * SMTP用户名（发件邮箱）
     */
    private String smtpUser;
    
    /**
     * SMTP密码/授权码
     */
    private String smtpPass;
    
    /**
     * 发件人名称
     */
    private String senderName;
    
    /**
     * 是否启用SSL
     */
    private Boolean useSsl;
    
    /**
     * 状态: 0-禁用, 1-启用
     */
    private Integer status;
    
    /**
     * 创建时间
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdTime;
    
    /**
     * 更新时间
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedTime;
}
