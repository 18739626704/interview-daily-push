package com.interview.push.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 分类实体
 */
@Data
@TableName("question_category")
public class QuestionCategory {
    
    @TableId(type = IdType.AUTO)
    private Long id;
    
    /**
     * 所属题库来源ID
     */
    private Long sourceId;
    
    /**
     * 父分类ID, 0表示顶级
     */
    private Long parentId;
    
    /**
     * 分类名称
     */
    private String name;
    
    /**
     * 原始ID（语雀文档ID）
     */
    private String originalId;
    
    /**
     * 排序
     */
    private Integer sortOrder;
    
    /**
     * 层级
     */
    private Integer level;
    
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
     * 子分类（非数据库字段）
     */
    @TableField(exist = false)
    private List<QuestionCategory> children;
    
    /**
     * 题目数量（非数据库字段）
     */
    @TableField(exist = false)
    private Integer questionCount;
    
    /**
     * 完整路径（非数据库字段，如：面试必备 / 大厂面试流程）
     */
    @TableField(exist = false)
    private String fullPath;
}
