package com.interview.push.service;

import com.interview.push.entity.QuestionSource;
import com.interview.push.service.impl.YuqueParserServiceImpl;

/**
 * 语雀解析服务
 */
public interface YuqueParserService {
    
    /**
     * 解析语雀链接并保存
     * @param source 题库来源
     * @return 解析结果
     */
    YuqueParserServiceImpl.ParseResult parseAndSave(QuestionSource source);
}
