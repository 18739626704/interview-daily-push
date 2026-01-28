package com.interview.push.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 题目实体
 */
@Data
@TableName("question")
public class Question {
    
    @TableId(type = IdType.AUTO)
    private Long id;
    
    /**
     * 所属题库来源ID
     */
    private Long sourceId;
    
    /**
     * 所属分类ID
     */
    private Long categoryId;
    
    /**
     * 题目标题
     */
    private String title;
    
    /**
     * 题目内容/答案
     */
    private String content;
    
    /**
     * 原始链接
     */
    private String originalUrl;
    
    /**
     * 原始ID
     */
    private String originalId;
    
    /**
     * 排序
     */
    private Integer sortOrder;
    
    /**
     * 难度: 1-简单, 2-中等, 3-困难
     */
    private Integer difficulty;
    
    /**
     * 查看次数
     */
    private Integer viewCount;
    
    /**
     * 推送次数
     */
    private Integer pushCount;
    
    /**
     * 最后推送时间
     */
    private LocalDateTime lastPushTime;
    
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
    
    /**
     * 逻辑删除
     */
    @TableLogic
    private Integer deleted;
    
    /**
     * 分类名称（非数据库字段）
     */
    @TableField(exist = false)
    private String categoryName;
    
    /**
     * 来源名称（非数据库字段）
     */
    @TableField(exist = false)
    private String sourceName;
}
