package com.interview.push.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 题库来源实体
 */
@Data
@TableName("question_source")
public class QuestionSource {
    
    @TableId(type = IdType.AUTO)
    private Long id;
    
    /**
     * 题库名称
     */
    private String name;
    
    /**
     * 题库链接
     */
    private String url;
    
    /**
     * 来源类型: yuque/other
     */
    private String sourceType;
    
    /**
     * 描述
     */
    private String description;
    
    /**
     * 访问Cookie（用于需要登录的页面）
     */
    private String cookie;
    
    /**
     * 状态: 0-禁用, 1-启用
     */
    private Integer status;
    
    /**
     * 同步状态: 0-未同步, 1-同步中, 2-已同步, 3-同步失败
     */
    private Integer syncStatus;
    
    /**
     * 同步结果消息（成功数量或错误信息）
     */
    private String syncMessage;
    
    /**
     * 最后同步时间
     */
    private LocalDateTime lastSyncTime;
    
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
    
    /**
     * 逻辑删除
     */
    @TableLogic
    private Integer deleted;
}
