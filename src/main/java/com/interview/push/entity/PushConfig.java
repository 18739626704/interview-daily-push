package com.interview.push.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 推送配置实体
 */
@Data
@TableName("push_config")
public class PushConfig {
    
    @TableId(type = IdType.AUTO)
    private Long id;
    
    /**
     * 用户ID
     */
    private Long userId;
    
    /**
     * 选中的题库来源ID，逗号分隔
     */
    private String sourceIds;
    
    /**
     * 选中的分类ID，逗号分隔
     */
    private String categoryIds;
    
    /**
     * 推送模式: order-顺序/random-随机
     */
    private String pushMode;
    
    /**
     * 当前推送位置（顺序模式）
     */
    private Integer currentIndex;
    
    /**
     * 是否启用邮件推送: 0-否, 1-是
     */
    private Integer emailEnabled;
    
    /**
     * 每次推送题目数量
     */
    private Integer dailyCount;
    
    /**
     * 推送日期类型: everyday-每天, workday-工作日, weekend-周末
     */
    private String pushDayType;
    
    /**
     * 推送时间点，多个用逗号分隔，如: 09:00,12:00,18:00
     */
    private String pushTimes;
    
    /**
     * 选择的SMTP配置ID
     */
    private Long smtpConfigId;
    
    /**
     * 接收邮箱列表，多个用逗号分隔
     */
    private String receiveEmails;
    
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
