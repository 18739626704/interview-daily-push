package com.interview.push.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 推送记录实体
 */
@Data
@TableName("push_record")
public class PushRecord {
    
    @TableId(type = IdType.AUTO)
    private Long id;
    
    /**
     * 题目ID
     */
    private Long questionId;
    
    /**
     * 用户ID
     */
    private Long userId;
    
    /**
     * 推送模式: order/random
     */
    private String pushMode;
    
    /**
     * 推送时间
     */
    private LocalDateTime pushTime;
    
    /**
     * 创建时间
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdTime;
}
