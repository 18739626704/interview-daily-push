package com.interview.push.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.interview.push.entity.QuestionCategory;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 分类 Mapper
 */
@Mapper
public interface QuestionCategoryMapper extends BaseMapper<QuestionCategory> {
    
    /**
     * 统计分类下的题目数量
     */
    @Select("SELECT COUNT(*) FROM question WHERE category_id = #{categoryId} AND deleted = 0")
    Integer countQuestionsByCategoryId(@Param("categoryId") Long categoryId);
}
