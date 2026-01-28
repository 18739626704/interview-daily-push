package com.interview.push.service.impl;

import cn.hutool.http.HttpRequest;
import cn.hutool.http.HttpResponse;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.interview.push.entity.Question;
import com.interview.push.entity.QuestionCategory;
import com.interview.push.entity.QuestionSource;
import com.interview.push.mapper.QuestionMapper;
import com.interview.push.service.QuestionCategoryService;
import com.interview.push.service.QuestionService;
import com.interview.push.service.QuestionSourceService;
import com.vladsch.flexmark.ext.autolink.AutolinkExtension;
import com.vladsch.flexmark.ext.tables.TablesExtension;
import com.vladsch.flexmark.html.HtmlRenderer;
import com.vladsch.flexmark.parser.Parser;
import com.vladsch.flexmark.util.ast.Node;
import com.vladsch.flexmark.util.data.MutableDataSet;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 题目服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class QuestionServiceImpl extends ServiceImpl<QuestionMapper, Question> implements QuestionService {
    
    private final QuestionSourceService questionSourceService;
    private final QuestionCategoryService questionCategoryService;
    private final Random random = new Random();
    
    @Override
    public IPage<Question> pageQuestions(Integer pageNum, Integer pageSize, Long sourceId, Long categoryId, String keyword) {
        LambdaQueryWrapper<Question> wrapper = new LambdaQueryWrapper<Question>()
                .eq(Question::getStatus, 1)
                .eq(sourceId != null, Question::getSourceId, sourceId)
                .like(StringUtils.hasText(keyword), Question::getTitle, keyword)
                .orderByAsc(Question::getSortOrder)
                .orderByDesc(Question::getCreatedTime);
        
        // 如果指定了分类，获取该分类及其所有子分类的ID
        if (categoryId != null) {
            List<Long> categoryIds = questionCategoryService.getCategoryIdsWithChildren(categoryId);
            if (!CollectionUtils.isEmpty(categoryIds)) {
                wrapper.in(Question::getCategoryId, categoryIds);
            } else {
                wrapper.eq(Question::getCategoryId, categoryId);
            }
        }
        
        IPage<Question> page = page(new Page<>(pageNum, pageSize), wrapper);
        
        // 批量填充分类名称和来源名称（避免N+1查询）
        batchFillExtraInfo(page.getRecords());
        
        return page;
    }
    
    /**
     * 批量填充额外信息（优化N+1查询）
     */
    private void batchFillExtraInfo(List<Question> questions) {
        if (CollectionUtils.isEmpty(questions)) {
            return;
        }
        
        // 收集所有需要查询的sourceId和categoryId
        Set<Long> sourceIds = questions.stream()
                .map(Question::getSourceId)
                .filter(id -> id != null)
                .collect(Collectors.toSet());
        
        Set<Long> categoryIds = questions.stream()
                .map(Question::getCategoryId)
                .filter(id -> id != null && id > 0)
                .collect(Collectors.toSet());
        
        // 批量查询来源
        Map<Long, QuestionSource> sourceMap = new HashMap<>();
        if (!sourceIds.isEmpty()) {
            List<QuestionSource> sources = questionSourceService.listByIds(sourceIds);
            sourceMap = sources.stream().collect(Collectors.toMap(QuestionSource::getId, s -> s));
        }
        
        // 批量查询分类
        Map<Long, QuestionCategory> categoryMap = new HashMap<>();
        if (!categoryIds.isEmpty()) {
            List<QuestionCategory> categories = questionCategoryService.listByIds(categoryIds);
            categoryMap = categories.stream().collect(Collectors.toMap(QuestionCategory::getId, c -> c));
            
            // 预先收集所有父分类ID，一次性查询
            Set<Long> parentIds = new HashSet<>();
            for (QuestionCategory cat : categories) {
                collectParentIds(cat, parentIds);
            }
            if (!parentIds.isEmpty()) {
                parentIds.removeAll(categoryIds); // 移除已查询的
                if (!parentIds.isEmpty()) {
                    List<QuestionCategory> parentCategories = questionCategoryService.listByIds(parentIds);
                    for (QuestionCategory pc : parentCategories) {
                        categoryMap.put(pc.getId(), pc);
                    }
                }
            }
        }
        
        // 填充数据
        for (Question question : questions) {
            if (question.getSourceId() != null) {
                QuestionSource source = sourceMap.get(question.getSourceId());
                if (source != null) {
                    question.setSourceName(source.getName());
                }
            }
            if (question.getCategoryId() != null && question.getCategoryId() > 0) {
                QuestionCategory category = categoryMap.get(question.getCategoryId());
                if (category != null) {
                    String categoryPath = buildCategoryPathFromMap(category, categoryMap);
                    question.setCategoryName(categoryPath);
                }
            }
        }
    }
    
    /**
     * 收集分类的所有父ID
     */
    private void collectParentIds(QuestionCategory category, Set<Long> parentIds) {
        if (category.getParentId() != null && category.getParentId() > 0) {
            parentIds.add(category.getParentId());
        }
    }
    
    /**
     * 从Map中构建分类完整路径
     */
    private String buildCategoryPathFromMap(QuestionCategory category, Map<Long, QuestionCategory> categoryMap) {
        if (category.getParentId() == null || category.getParentId() == 0) {
            return category.getName();
        }
        
        QuestionCategory parent = categoryMap.get(category.getParentId());
        if (parent == null) {
            return category.getName();
        }
        
        return buildCategoryPathFromMap(parent, categoryMap) + " / " + category.getName();
    }
    
    @Override
    public Question getNextQuestion(List<Long> sourceIds, List<Long> categoryIds, Integer currentIndex) {
        LambdaQueryWrapper<Question> wrapper = buildConditionWrapper(sourceIds, categoryIds);
        wrapper.orderByAsc(Question::getSourceId)
               .orderByAsc(Question::getCategoryId)
               .orderByAsc(Question::getSortOrder)
               .last("LIMIT " + currentIndex + ", 1");
        
        Question question = getOne(wrapper);
        if (question != null) {
            fillExtraInfo(question);
        }
        return question;
    }
    
    @Override
    public Question getRandomQuestion(List<Long> sourceIds, List<Long> categoryIds) {
        long total = countByCondition(sourceIds, categoryIds);
        if (total == 0) {
            return null;
        }
        
        int randomIndex = random.nextInt((int) total);
        return getNextQuestion(sourceIds, categoryIds, randomIndex);
    }
    
    @Override
    public long countByCondition(List<Long> sourceIds, List<Long> categoryIds) {
        LambdaQueryWrapper<Question> wrapper = buildConditionWrapper(sourceIds, categoryIds);
        return count(wrapper);
    }
    
    @Override
    public void incrementViewCount(Long questionId) {
        update(new LambdaUpdateWrapper<Question>()
                .eq(Question::getId, questionId)
                .setSql("view_count = view_count + 1"));
    }
    
    @Override
    public void incrementPushCount(Long questionId) {
        update(new LambdaUpdateWrapper<Question>()
                .eq(Question::getId, questionId)
                .setSql("push_count = push_count + 1")
                .set(Question::getLastPushTime, LocalDateTime.now()));
    }
    
    /**
     * 构建查询条件
     */
    private LambdaQueryWrapper<Question> buildConditionWrapper(List<Long> sourceIds, List<Long> categoryIds) {
        LambdaQueryWrapper<Question> wrapper = new LambdaQueryWrapper<Question>()
                .eq(Question::getStatus, 1);
        
        if (!CollectionUtils.isEmpty(sourceIds)) {
            wrapper.in(Question::getSourceId, sourceIds);
        }
        if (!CollectionUtils.isEmpty(categoryIds)) {
            // 获取所有分类及其子分类的ID
            List<Long> allCategoryIds = questionCategoryService.getCategoryIdsWithChildren(categoryIds);
            if (!CollectionUtils.isEmpty(allCategoryIds)) {
                wrapper.in(Question::getCategoryId, allCategoryIds);
            }
        }
        
        return wrapper;
    }
    
    /**
     * 填充额外信息
     */
    private void fillExtraInfo(Question question) {
        if (question.getSourceId() != null) {
            QuestionSource source = questionSourceService.getById(question.getSourceId());
            if (source != null) {
                question.setSourceName(source.getName());
            }
        }
        if (question.getCategoryId() != null && question.getCategoryId() > 0) {
            QuestionCategory category = questionCategoryService.getById(question.getCategoryId());
            if (category != null) {
                // 构建完整的分类路径（如：面试必备 / 大厂面试流程）
                String categoryPath = buildCategoryPath(category);
                question.setCategoryName(categoryPath);
            }
        }
    }
    
    /**
     * 构建分类完整路径
     */
    private String buildCategoryPath(QuestionCategory category) {
        if (category.getParentId() == null || category.getParentId() == 0) {
            return category.getName();
        }
        
        // 获取父分类
        QuestionCategory parent = questionCategoryService.getById(category.getParentId());
        if (parent == null) {
            return category.getName();
        }
        
        // 递归构建路径
        return buildCategoryPath(parent) + " / " + category.getName();
    }
    
    /**
     * 获取题目详情（包含内容）
     * 如果内容为空，会尝试从原文链接抓取
     */
    @Override
    public Question getQuestionWithContent(Long questionId) {
        Question question = getById(questionId);
        if (question == null) {
            return null;
        }
        
        // 获取来源信息（只查询一次，用于填充名称和获取Cookie）
        QuestionSource source = null;
        if (question.getSourceId() != null) {
            source = questionSourceService.getById(question.getSourceId());
            if (source != null) {
                question.setSourceName(source.getName());
            }
        }
        
        // 获取分类信息并构建完整路径
        if (question.getCategoryId() != null && question.getCategoryId() > 0) {
            QuestionCategory category = questionCategoryService.getById(question.getCategoryId());
            if (category != null) {
                String categoryPath = buildCategoryPath(category);
                question.setCategoryName(categoryPath);
            }
        }
        
        // 如果内容为空且有原文链接，尝试抓取
        if (!StringUtils.hasText(question.getContent()) && StringUtils.hasText(question.getOriginalUrl())) {
            log.info("题目内容为空，尝试抓取: {}", question.getOriginalUrl());
            String cookie = source != null ? source.getCookie() : null;
            String content = fetchDocContent(question, cookie);
            if (StringUtils.hasText(content)) {
                // 保存抓取到的内容
                question.setContent(content);
                update(new LambdaUpdateWrapper<Question>()
                        .eq(Question::getId, questionId)
                        .set(Question::getContent, content));
                log.info("成功抓取并保存题目内容, ID: {}", questionId);
            }
        }
        
        return question;
    }
    
    /**
     * 抓取文档内容
     * 语雀是SPA应用，直接抓取HTML无法获取内容
     * 需要使用语雀的内部API来获取文档内容
     */
    private String fetchDocContent(Question question, String cookie) {
        String url = question.getOriginalUrl();
        log.info("开始抓取文档: {}", url);
        
        // 方法1: 尝试使用语雀内部API获取内容
        String content = fetchViaYuqueApi(url, cookie);
        if (StringUtils.hasText(content)) {
            return content;
        }
        
        // 方法2: 尝试从HTML页面的__INITIAL_STATE__提取
        content = fetchViaHtmlPage(url, cookie);
        if (StringUtils.hasText(content)) {
            return content;
        }
        
        log.warn("所有方法都无法获取文档内容: {}", url);
        return null;
    }
    
    /**
     * 通过语雀内部API获取文档内容
     * 使用浏览器同款的内部API，需要Cookie认证
     */
    private String fetchViaYuqueApi(String originalUrl, String cookie) {
        try {
            // 解析URL获取用户名、知识库和文档slug
            // 格式: https://www.yuque.com/{user}/{repo}/{slug}
            java.net.URI uri = java.net.URI.create(originalUrl);
            String path = uri.getPath();
            String[] parts = path.split("/");
            
            if (parts.length < 4) {
                log.debug("URL格式不符合语雀文档格式: {}", originalUrl);
                return null;
            }
            
            String user = parts[1];
            String repo = parts[2];
            String slug = parts[3];
            
            log.debug("解析语雀URL: user={}, repo={}, slug={}", user, repo, slug);
            
            // 方法1: 使用内部API（浏览器使用的API）
            // 格式: /api/docs/{user}/{repo}/{slug}
            String internalApiUrl = "https://www.yuque.com/api/docs/" + user + "/" + repo + "/" + slug;
            log.debug("尝试内部API: {}", internalApiUrl);
            
            HttpResponse response = HttpRequest.get(internalApiUrl)
                    .timeout(30000)
                    .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36")
                    .header("Accept", "application/json")
                    .header("Referer", originalUrl)
                    .header("X-Requested-With", "XMLHttpRequest")
                    .header("Cookie", StringUtils.hasText(cookie) ? cookie : "")
                    .execute();
            
            log.debug("内部API响应状态码: {}", response.getStatus());
            
            if (response.getStatus() == 200) {
                String content = extractContentFromApiResponse(response.body());
                if (StringUtils.hasText(content)) {
                    log.info("通过内部API成功获取文档内容，长度: {}", content.length());
                    return content;
                }
            }
            
            // 方法2: 尝试另一种内部API格式
            String altApiUrl = "https://www.yuque.com/" + user + "/" + repo + "/" + slug + "/markdown?plain=true&linebreak=false&anchor=false";
            log.debug("尝试Markdown API: {}", altApiUrl);
            
            HttpResponse mdResponse = HttpRequest.get(altApiUrl)
                    .timeout(30000)
                    .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                    .header("Accept", "*/*")
                    .header("Referer", originalUrl)
                    .header("Cookie", StringUtils.hasText(cookie) ? cookie : "")
                    .execute();
            
            log.debug("Markdown API响应状态码: {}", mdResponse.getStatus());
            
            if (mdResponse.getStatus() == 200) {
                String mdContent = mdResponse.body();
                if (StringUtils.hasText(mdContent) && mdContent.length() > 100) {
                    // 将Markdown转换为HTML
                    log.info("通过Markdown API成功获取文档内容，长度: {}", mdContent.length());
                    String htmlContent = convertMarkdownToHtml(mdContent);
                    return "<div class='markdown-body'>" + htmlContent + "</div>";
                }
            }
            
            return null;
            
        } catch (Exception e) {
            log.debug("通过API获取文档失败: {}", e.getMessage());
            return null;
        }
    }
    
    /**
     * 从API响应中提取内容
     */
    private String extractContentFromApiResponse(String responseBody) {
        try {
            JSONObject json = JSONUtil.parseObj(responseBody);
            
            // 尝试多种路径
            JSONObject data = json.getJSONObject("data");
            if (data != null) {
                String bodyHtml = data.getStr("body_html");
                if (StringUtils.hasText(bodyHtml)) {
                    return bodyHtml;
                }
                String body = data.getStr("body");
                if (StringUtils.hasText(body)) {
                    return body;
                }
                String content = data.getStr("content");
                if (StringUtils.hasText(content)) {
                    return content;
                }
            }
            
            // 直接从顶层获取
            String bodyHtml = json.getStr("body_html");
            if (StringUtils.hasText(bodyHtml)) {
                return bodyHtml;
            }
            String body = json.getStr("body");
            if (StringUtils.hasText(body)) {
                return body;
            }
            
            return null;
        } catch (Exception e) {
            log.debug("解析API响应失败: {}", e.getMessage());
            return null;
        }
    }
    
    /**
     * 将Markdown转换为HTML
     */
    private String convertMarkdownToHtml(String markdown) {
        try {
            MutableDataSet options = new MutableDataSet();
            // 启用表格扩展
            options.set(Parser.EXTENSIONS, java.util.Arrays.asList(
                TablesExtension.create(),
                AutolinkExtension.create()
            ));
            
            Parser parser = Parser.builder(options).build();
            HtmlRenderer renderer = HtmlRenderer.builder(options).build();
            
            Node document = parser.parse(markdown);
            String html = renderer.render(document);
            
            // 处理语雀链接，转换为本地查看
            html = processYuqueLinks(html);
            
            return html;
        } catch (Exception e) {
            log.warn("Markdown转换HTML失败: {}", e.getMessage());
            // 降级：简单处理换行和链接
            return simpleMarkdownToHtml(markdown);
        }
    }
    
    /**
     * 处理语雀链接，将其转换为本地查看链接
     * 例如: https://www.yuque.com/hollis666/xx04wa/wgcs7a -> javascript:viewYuqueDoc('hollis666','xx04wa','wgcs7a')
     */
    private String processYuqueLinks(String html) {
        if (html == null) return html;
        
        // 匹配语雀链接: https://www.yuque.com/{user}/{repo}/{slug}
        Pattern pattern = Pattern.compile(
            "href=\"(https?://(?:www\\.)?yuque\\.com/([^/\"]+)/([^/\"]+)/([^/\"\\?#]+))\"",
            Pattern.CASE_INSENSITIVE
        );
        
        Matcher matcher = pattern.matcher(html);
        StringBuffer sb = new StringBuffer();
        
        while (matcher.find()) {
            String fullUrl = matcher.group(1);
            String user = matcher.group(2);
            String repo = matcher.group(3);
            String slug = matcher.group(4);
            
            // 转换为本地查看的JavaScript调用
            String replacement = String.format(
                "href=\"javascript:void(0)\" onclick=\"viewYuqueDoc('%s','%s','%s')\" data-original-url=\"%s\"",
                user, repo, slug, fullUrl
            );
            matcher.appendReplacement(sb, replacement);
        }
        matcher.appendTail(sb);
        
        return sb.toString();
    }
    
    /**
     * 简单的Markdown转HTML（降级方案）
     */
    private String simpleMarkdownToHtml(String markdown) {
        if (markdown == null) return "";
        
        String html = markdown;
        
        // 处理粗体 **text** 或 __text__
        html = html.replaceAll("\\*\\*(.+?)\\*\\*", "<strong>$1</strong>");
        html = html.replaceAll("__(.+?)__", "<strong>$1</strong>");
        
        // 处理斜体 *text* 或 _text_
        html = html.replaceAll("\\*(.+?)\\*", "<em>$1</em>");
        html = html.replaceAll("_(.+?)_", "<em>$1</em>");
        
        // 处理链接 [text](url)
        html = html.replaceAll("\\[([^\\]]+)\\]\\(([^)]+)\\)", "<a href=\"$2\" target=\"_blank\">$1</a>");
        
        // 处理标题
        html = html.replaceAll("(?m)^######\\s+(.+)$", "<h6>$1</h6>");
        html = html.replaceAll("(?m)^#####\\s+(.+)$", "<h5>$1</h5>");
        html = html.replaceAll("(?m)^####\\s+(.+)$", "<h4>$1</h4>");
        html = html.replaceAll("(?m)^###\\s+(.+)$", "<h3>$1</h3>");
        html = html.replaceAll("(?m)^##\\s+(.+)$", "<h2>$1</h2>");
        html = html.replaceAll("(?m)^#\\s+(.+)$", "<h1>$1</h1>");
        
        // 处理无序列表
        html = html.replaceAll("(?m)^[*+-]\\s+(.+)$", "<li>$1</li>");
        
        // 处理分隔线
        html = html.replaceAll("(?m)^[*-]{3,}$", "<hr>");
        
        // 处理换行
        html = html.replace("\n\n", "</p><p>");
        html = html.replace("\n", "<br>");
        
        // 包裹段落
        html = "<p>" + html + "</p>";
        
        return html;
    }
    
    /**
     * 通过HTML页面获取内容（备用方案）
     */
    private String fetchViaHtmlPage(String url, String cookie) {
        try {
            HttpRequest request = HttpRequest.get(url)
                    .timeout(30000)
                    .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36")
                    .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,image/webp,*/*;q=0.8")
                    .header("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8")
                    .header("Referer", "https://www.yuque.com/");
            
            if (StringUtils.hasText(cookie)) {
                request.header("Cookie", cookie);
            }
            
            HttpResponse response = request.execute();
            if (response.getStatus() != 200) {
                log.warn("获取HTML页面失败，状态码: {}", response.getStatus());
                return null;
            }
            
            String html = response.body();
            log.debug("获取到HTML内容，长度: {}", html != null ? html.length() : 0);
            
            // 检查是否需要登录
            if (html != null && (html.contains("请登录后查看") || html.contains("\"needLogin\":true"))) {
                log.warn("文档需要登录才能查看: {}", url);
                return "<p class='text-warning'>此内容需要登录才能查看，请确保已配置正确的Cookie</p>";
            }
            
            // 尝试从 __INITIAL_STATE__ 获取文档内容
            String content = extractContentFromInitialState(html);
            if (StringUtils.hasText(content)) {
                log.info("从__INITIAL_STATE__成功提取内容，长度: {}", content.length());
                return content;
            }
            
            return null;
        } catch (Exception e) {
            log.error("获取HTML页面失败: {}", e.getMessage());
            return null;
        }
    }
    
    /**
     * 从 __INITIAL_STATE__ 提取内容
     */
    private String extractContentFromInitialState(String html) {
        try {
            // 语雀使用 decodeURIComponent 编码的JSON
            // 格式: window.__INITIAL_STATE__ = JSON.parse(decodeURIComponent("...encoded json..."))
            Pattern pattern = Pattern.compile("decodeURIComponent\\(\"([^\"]+)\"\\)");
            Matcher matcher = pattern.matcher(html);
            
            while (matcher.find()) {
                String encoded = matcher.group(1);
                try {
                    String decoded = java.net.URLDecoder.decode(encoded, "UTF-8");
                    log.debug("找到URL编码数据，解码后长度: {}", decoded.length());
                    
                    // 尝试解析JSON
                    if (decoded.startsWith("{")) {
                        JSONObject json = JSONUtil.parseObj(decoded);
                        log.debug("JSON解析成功，顶层keys: {}", json.keySet());
                        
                        String content = tryExtractContent(json);
                        if (StringUtils.hasText(content)) {
                            log.info("从__INITIAL_STATE__成功提取内容");
                            return content;
                        }
                    }
                } catch (Exception e) {
                    log.debug("解析编码数据失败: {}", e.getMessage());
                }
            }
            
            // 备用方案：直接搜索body_html字段（URL编码格式）
            // 语雀的body_html是URL编码的，格式如: "body_html":"%3Cdiv%20..."
            Pattern bodyPattern = Pattern.compile("\"body_html\"\\s*:\\s*\"(%[0-9A-Fa-f][^\"]{100,})\"");
            Matcher bodyMatcher = bodyPattern.matcher(html);
            if (bodyMatcher.find()) {
                String encodedBody = bodyMatcher.group(1);
                try {
                    String body = java.net.URLDecoder.decode(encodedBody, "UTF-8");
                    log.info("直接从HTML中匹配到URL编码的body_html，解码后长度: {}", body.length());
                    return body;
                } catch (Exception e) {
                    log.debug("body_html URL解码失败: {}", e.getMessage());
                }
            }
            
            // 备用方案2：直接搜索非编码的body_html
            Pattern plainBodyPattern = Pattern.compile("\"body_html\"\\s*:\\s*\"(<[^\"]{100,})\"");
            Matcher plainBodyMatcher = plainBodyPattern.matcher(html);
            if (plainBodyMatcher.find()) {
                String body = plainBodyMatcher.group(1);
                // 处理转义字符
                body = body.replace("\\n", "\n")
                           .replace("\\t", "\t")
                           .replace("\\\"", "\"")
                           .replace("\\/", "/")
                           .replace("\\u003c", "<")
                           .replace("\\u003e", ">")
                           .replace("\\u0026", "&");
                log.info("直接从HTML中匹配到body_html，长度: {}", body.length());
                return body;
            }
            
            log.debug("未能从HTML中提取到文档内容");
            
        } catch (Exception e) {
            log.debug("从JSON提取文档内容失败: {}", e.getMessage());
        }
        return null;
    }
    
    /**
     * 尝试从JSON中提取文档内容
     */
    private String tryExtractContent(JSONObject json) {
        // 路径1: doc.body_html 或 doc.body
        JSONObject docObj = json.getJSONObject("doc");
        if (docObj != null) {
            String bodyHtml = docObj.getStr("body_html");
            if (StringUtils.hasText(bodyHtml)) {
                return bodyHtml;
            }
            String body = docObj.getStr("body");
            if (StringUtils.hasText(body)) {
                return body;
            }
            // 尝试 content 字段
            String content = docObj.getStr("content");
            if (StringUtils.hasText(content)) {
                return content;
            }
        }
        
        // 路径2: book.doc.body_html
        JSONObject bookObj = json.getJSONObject("book");
        if (bookObj != null) {
            JSONObject bookDoc = bookObj.getJSONObject("doc");
            if (bookDoc != null) {
                String bodyHtml = bookDoc.getStr("body_html");
                if (StringUtils.hasText(bodyHtml)) {
                    return bodyHtml;
                }
                String body = bookDoc.getStr("body");
                if (StringUtils.hasText(body)) {
                    return body;
                }
            }
        }
        
        // 路径3: data.doc.body_html
        JSONObject dataObj = json.getJSONObject("data");
        if (dataObj != null) {
            JSONObject dataDoc = dataObj.getJSONObject("doc");
            if (dataDoc != null) {
                String bodyHtml = dataDoc.getStr("body_html");
                if (StringUtils.hasText(bodyHtml)) {
                    return bodyHtml;
                }
            }
        }
        
        return null;
    }
    
    /**
     * 获取语雀文档内容（用于内部链接跳转）
     * 优先从数据库查找，找不到再抓取
     */
    @Override
    public Map<String, String> fetchYuqueDocContent(String url) {
        Map<String, String> result = new HashMap<>();
        
        try {
            log.info("获取语雀文档: {}", url);
            
            // 1. 首先在数据库中查找是否已有该文档
            Question existingQuestion = findQuestionByOriginalUrl(url);
            
            if (existingQuestion != null) {
                log.info("在数据库中找到文档: id={}, title={}", existingQuestion.getId(), existingQuestion.getTitle());
                
                // 如果内容为空，尝试抓取
                if (!StringUtils.hasText(existingQuestion.getContent())) {
                    String cookie = getFirstAvailableCookie();
                    String content = fetchDocContent(existingQuestion, cookie);
                    if (StringUtils.hasText(content)) {
                        existingQuestion.setContent(content);
                        // 保存到数据库
                        update(new LambdaUpdateWrapper<Question>()
                                .eq(Question::getId, existingQuestion.getId())
                                .set(Question::getContent, content));
                        log.info("已抓取并保存文档内容: id={}", existingQuestion.getId());
                    }
                }
                
                result.put("id", String.valueOf(existingQuestion.getId()));
                result.put("title", existingQuestion.getTitle());
                result.put("content", existingQuestion.getContent() != null ? 
                        "<div class='markdown-body'>" + existingQuestion.getContent() + "</div>" : 
                        "<p class='text-muted'>暂无内容</p>");
                result.put("originalUrl", existingQuestion.getOriginalUrl());
                
                // 增加查看次数
                incrementViewCount(existingQuestion.getId());
                
                return result;
            }
            
            // 2. 数据库中没有，尝试抓取内容
            log.info("数据库中未找到文档，尝试抓取: {}", url);
            
            String cookie = getFirstAvailableCookie();
            
            // 创建临时Question对象用于获取内容
            Question tempQuestion = new Question();
            tempQuestion.setOriginalUrl(url);
            
            // 尝试获取内容
            String content = fetchDocContent(tempQuestion, cookie);
            
            if (StringUtils.hasText(content)) {
                // 从URL中提取标题（尝试从内容中获取更好的标题）
                String title = extractTitleFromContent(content);
                if (!StringUtils.hasText(title)) {
                    // 降级：使用URL中的slug作为标题
                    title = extractSlugFromUrl(url);
                }
                
                result.put("title", title);
                result.put("content", "<div class='markdown-body'>" + content + "</div>");
                result.put("originalUrl", url);
                
                log.info("成功抓取文档内容: title={}", title);
            } else {
                log.warn("无法获取文档内容: {}", url);
            }
            
        } catch (Exception e) {
            log.error("获取语雀文档失败: {}, error: {}", url, e.getMessage());
        }
        
        return result;
    }
    
    /**
     * 根据原始URL查找题目
     */
    private Question findQuestionByOriginalUrl(String url) {
        // 标准化URL（去除末尾斜杠、查询参数等）
        String normalizedUrl = normalizeUrl(url);
        
        // 精确匹配
        Question question = getOne(new LambdaQueryWrapper<Question>()
                .eq(Question::getOriginalUrl, url)
                .eq(Question::getStatus, 1));
        
        if (question != null) {
            return question;
        }
        
        // 尝试模糊匹配（处理URL末尾有无斜杠的情况）
        question = getOne(new LambdaQueryWrapper<Question>()
                .like(Question::getOriginalUrl, normalizedUrl)
                .eq(Question::getStatus, 1)
                .last("LIMIT 1"));
        
        return question;
    }
    
    /**
     * 标准化URL
     */
    private String normalizeUrl(String url) {
        if (url == null) return "";
        // 去除查询参数和锚点
        int queryIndex = url.indexOf('?');
        if (queryIndex > 0) {
            url = url.substring(0, queryIndex);
        }
        int hashIndex = url.indexOf('#');
        if (hashIndex > 0) {
            url = url.substring(0, hashIndex);
        }
        // 去除末尾斜杠
        while (url.endsWith("/")) {
            url = url.substring(0, url.length() - 1);
        }
        return url;
    }
    
    /**
     * 获取第一个可用的Cookie
     */
    private String getFirstAvailableCookie() {
        List<QuestionSource> sources = questionSourceService.list();
        for (QuestionSource source : sources) {
            if (StringUtils.hasText(source.getCookie())) {
                return source.getCookie();
            }
        }
        return null;
    }
    
    /**
     * 从内容中提取标题
     */
    private String extractTitleFromContent(String content) {
        if (content == null) return null;
        
        // 尝试从HTML中提取h1或h2标题
        Pattern h1Pattern = Pattern.compile("<h1[^>]*>([^<]+)</h1>", Pattern.CASE_INSENSITIVE);
        Matcher h1Matcher = h1Pattern.matcher(content);
        if (h1Matcher.find()) {
            return h1Matcher.group(1).trim();
        }
        
        Pattern h2Pattern = Pattern.compile("<h2[^>]*>([^<]+)</h2>", Pattern.CASE_INSENSITIVE);
        Matcher h2Matcher = h2Pattern.matcher(content);
        if (h2Matcher.find()) {
            return h2Matcher.group(1).trim();
        }
        
        // 尝试从Markdown中提取标题
        Pattern mdH1Pattern = Pattern.compile("^#\\s+(.+)$", Pattern.MULTILINE);
        Matcher mdH1Matcher = mdH1Pattern.matcher(content);
        if (mdH1Matcher.find()) {
            return mdH1Matcher.group(1).trim();
        }
        
        return null;
    }
    
    /**
     * 从URL中提取slug
     */
    private String extractSlugFromUrl(String url) {
        try {
            java.net.URI uri = java.net.URI.create(url);
            String path = uri.getPath();
            String[] parts = path.split("/");
            return parts.length >= 4 ? parts[3] : "文档";
        } catch (Exception e) {
            return "文档";
        }
    }
}
