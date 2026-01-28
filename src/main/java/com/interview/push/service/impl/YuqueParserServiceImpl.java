package com.interview.push.service.impl;

import cn.hutool.http.HttpRequest;
import cn.hutool.http.HttpResponse;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.interview.push.entity.Question;
import com.interview.push.entity.QuestionCategory;
import com.interview.push.entity.QuestionSource;
import com.interview.push.mapper.QuestionCategoryMapper;
import com.interview.push.mapper.QuestionMapper;
import com.interview.push.service.YuqueParserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 语雀解析服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class YuqueParserServiceImpl implements YuqueParserService {
    
    private final QuestionCategoryMapper categoryMapper;
    private final QuestionMapper questionMapper;
    
    /**
     * 解析结果
     */
    public static class ParseResult {
        public int categoryCount = 0;
        public int questionCount = 0;
        public String errorMessage = null;
        public boolean success = false;
    }
    
    @Override
    @Transactional
    public ParseResult parseAndSave(QuestionSource source) {
        log.info("开始解析语雀链接: {}", source.getUrl());
        ParseResult result = new ParseResult();
        
        try {
            // 清除该来源的旧数据
            clearOldData(source.getId());
            
            // 获取页面内容（支持Cookie）
            String html = fetchPageWithCookie(source.getUrl(), source.getCookie());
            
            if (html == null || html.isEmpty()) {
                result.errorMessage = "无法获取页面内容，请检查网络连接";
                return result;
            }
            
            // 检查页面内容
            log.debug("获取到页面内容长度: {}", html.length());
            
            // 检查是否需要登录 - 更精确的判断
            if (isLoginRequired(html)) {
                result.errorMessage = buildLoginErrorMessage(source.getUrl());
                log.warn("页面需要登录: {}", source.getUrl());
                return result;
            }
            
            Document doc = Jsoup.parse(html);
            
            // 检查页面标题是否为404
            String title = doc.title();
            if (title.contains("404") || title.contains("Not Found") || title.contains("找不到")) {
                result.errorMessage = "页面不存在或已被删除，请检查链接是否正确";
                return result;
            }
            
            // 尝试从页面中提取数据
            String script = extractInitialState(html);
            
            if (script != null) {
                log.info("找到 __INITIAL_STATE__ 数据，开始解析JSON");
                parseFromJson(source, script, result);
            } else {
                log.info("未找到 __INITIAL_STATE__，尝试HTML解析");
                // 降级方案：从HTML解析
                parseFromHtml(source, doc, result);
            }
            
            if (result.questionCount == 0 && result.categoryCount == 0) {
                result.errorMessage = "未能解析到任何题目。可能原因：\n1. 该知识库需要付费购买\n2. 需要登录语雀账号\n3. 页面结构已变化";
            } else {
                result.success = true;
                result.errorMessage = null;
            }
            
            log.info("语雀链接解析完成: {}, 分类: {}, 题目: {}", source.getUrl(), result.categoryCount, result.questionCount);
            return result;
            
        } catch (Exception e) {
            log.error("解析语雀链接失败: {}", source.getUrl(), e);
            result.errorMessage = "解析失败: " + e.getMessage();
            return result;
        }
    }
    
    /**
     * 判断是否需要登录
     */
    private boolean isLoginRequired(String html) {
        // 检查各种需要登录的标志
        if (html.contains("请登录后查看") || html.contains("登录后继续")) {
            return true;
        }
        if (html.contains("\"needLogin\":true")) {
            return true;
        }
        if (html.contains("sign-in") && html.contains("login-form")) {
            return true;
        }
        // 检查是否是付费内容提示
        if (html.contains("付费内容") || html.contains("购买后查看") || html.contains("订阅后查看")) {
            return true;
        }
        // 如果页面内容太短，可能是重定向到登录页
        if (html.length() < 5000 && (html.contains("redirect") || html.contains("location.href"))) {
            return true;
        }
        return false;
    }
    
    /**
     * 构建登录错误提示信息
     */
    private String buildLoginErrorMessage(String url) {
        StringBuilder sb = new StringBuilder();
        sb.append("该页面需要登录才能访问。\n\n");
        
        if (url.contains("hollis666") || url.contains("八股文")) {
            sb.append("【提示】这是付费知识库，需要：\n");
            sb.append("1. 在语雀购买该知识库\n");
            sb.append("2. 登录语雀后获取Cookie\n\n");
        }
        
        sb.append("【获取Cookie步骤】\n");
        sb.append("1. 用浏览器打开语雀并登录\n");
        sb.append("2. 访问该知识库页面\n");
        sb.append("3. 按F12打开开发者工具\n");
        sb.append("4. 切换到Network标签\n");
        sb.append("5. 刷新页面(F5)\n");
        sb.append("6. 点击第一个请求\n");
        sb.append("7. 在Headers中找到Cookie并复制全部内容");
        
        return sb.toString();
    }
    
    /**
     * 带Cookie获取页面
     */
    private String fetchPageWithCookie(String url, String cookie) {
        try {
            HttpRequest request = HttpRequest.get(url)
                    .timeout(30000)
                    .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36")
                    .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,image/webp,*/*;q=0.8")
                    .header("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8")
                    .header("Referer", "https://www.yuque.com/");
            
            if (StringUtils.hasText(cookie)) {
                request.header("Cookie", cookie);
                log.info("使用Cookie访问页面");
            }
            
            HttpResponse response = request.execute();
            
            // 检查响应状态
            if (response.getStatus() != 200) {
                log.warn("页面响应状态码: {}", response.getStatus());
            }
            
            return response.body();
        } catch (Exception e) {
            log.error("获取页面失败: {}", e.getMessage());
            return null;
        }
    }
    
    /**
     * 清除旧数据
     */
    private void clearOldData(Long sourceId) {
        questionMapper.delete(new LambdaQueryWrapper<Question>()
                .eq(Question::getSourceId, sourceId));
        categoryMapper.delete(new LambdaQueryWrapper<QuestionCategory>()
                .eq(QuestionCategory::getSourceId, sourceId));
    }
    
    /**
     * 提取 __INITIAL_STATE__ 数据
     */
    private String extractInitialState(String html) {
        // 尝试多种模式
        String[] patterns = {
            "window\\.__INITIAL_STATE__\\s*=\\s*(\\{.*?\\});\\s*</script>",
            "window\\.__INITIAL_STATE__\\s*=\\s*(\\{.*?\\})</script>",
            "decodeURIComponent\\(\"([^\"]+)\"\\)"
        };
        
        for (String patternStr : patterns) {
            Pattern pattern = Pattern.compile(patternStr, Pattern.DOTALL);
            Matcher matcher = pattern.matcher(html);
            if (matcher.find()) {
                String result = matcher.group(1);
                // 如果是URL编码的，解码
                if (patternStr.contains("decodeURIComponent")) {
                    try {
                        result = java.net.URLDecoder.decode(result, "UTF-8");
                    } catch (Exception e) {
                        log.warn("URL解码失败");
                    }
                }
                return result;
            }
        }
        return null;
    }
    
    /**
     * 从JSON数据解析
     */
    private void parseFromJson(QuestionSource source, String jsonStr, ParseResult result) {
        try {
            JSONObject json = JSONUtil.parseObj(jsonStr);
            
            // 尝试获取目录数据
            JSONObject book = json.getJSONObject("book");
            if (book != null) {
                JSONArray toc = book.getJSONArray("toc");
                if (toc != null && !toc.isEmpty()) {
                    log.info("找到目录数据，共 {} 项", toc.size());
                    parseToc(source, toc, result);
                    return;
                }
            }
            
            // 尝试其他数据结构
            JSONObject doc = json.getJSONObject("doc");
            if (doc != null) {
                // 单篇文档
                saveAsQuestion(source, null, doc);
                result.questionCount++;
            }
        } catch (Exception e) {
            log.warn("JSON解析失败: {}", e.getMessage());
        }
    }
    
    /**
     * 解析目录结构
     */
    private void parseToc(QuestionSource source, JSONArray toc, ParseResult result) {
        Map<String, Long> categoryMap = new HashMap<>();
        int sortOrder = 0;
        
        for (int i = 0; i < toc.size(); i++) {
            JSONObject item = toc.getJSONObject(i);
            String type = item.getStr("type");
            String title = item.getStr("title");
            String uuid = item.getStr("uuid");
            String parentUuid = item.getStr("parent_uuid", "");
            String url = item.getStr("url");
            
            // 跳过空标题
            if (!StringUtils.hasText(title)) {
                continue;
            }
            
            if ("TITLE".equals(type) || "META".equals(type)) {
                // 这是一个分类/文件夹
                QuestionCategory category = new QuestionCategory();
                category.setSourceId(source.getId());
                category.setName(title);
                category.setOriginalId(uuid);
                category.setSortOrder(sortOrder++);
                category.setStatus(1);
                
                // 设置父分类
                if (categoryMap.containsKey(parentUuid)) {
                    category.setParentId(categoryMap.get(parentUuid));
                    category.setLevel(2);
                } else {
                    category.setParentId(0L);
                    category.setLevel(1);
                }
                
                categoryMapper.insert(category);
                categoryMap.put(uuid, category.getId());
                result.categoryCount++;
                
            } else if ("DOC".equals(type)) {
                // 这是一个文档/题目
                Question question = new Question();
                question.setSourceId(source.getId());
                question.setTitle(title);
                question.setOriginalId(uuid);
                question.setOriginalUrl(buildDocUrl(source.getUrl(), url));
                question.setSortOrder(sortOrder++);
                question.setStatus(1);
                question.setViewCount(0);
                question.setPushCount(0);
                question.setDifficulty(1);
                
                // 设置分类
                if (categoryMap.containsKey(parentUuid)) {
                    question.setCategoryId(categoryMap.get(parentUuid));
                } else {
                    question.setCategoryId(0L);
                }
                
                questionMapper.insert(question);
                result.questionCount++;
            }
        }
    }
    
    /**
     * 从HTML解析（降级方案）
     */
    private void parseFromHtml(QuestionSource source, Document doc, ParseResult result) {
        // 尝试解析侧边栏目录 - 多种选择器
        Elements tocItems = doc.select(".ant-tree-treenode-switcher-close .ant-tree-title, " +
                ".ant-tree-treenode-switcher-open .ant-tree-title, " +
                ".catalog-item, .toc-item, .book-toc-item, " +
                "[data-testid='toc-item'], .ne-viewer-toc-item");
        
        log.info("HTML解析找到 {} 个目录项", tocItems.size());
        
        if (tocItems.isEmpty()) {
            // 尝试其他选择器
            tocItems = doc.select("a[href*='/']").not("[href*='javascript']");
        }
        
        int sortOrder = 0;
        for (Element item : tocItems) {
            String title = item.text().trim();
            String href = item.attr("href");
            
            if (title.isEmpty() || title.length() > 200) {
                continue;
            }
            
            // 过滤掉一些无效链接
            if (href.contains("javascript:") || href.equals("#") || href.isEmpty()) {
                continue;
            }
            
            // 过滤掉导航链接
            if (title.equals("首页") || title.equals("登录") || title.equals("注册")) {
                continue;
            }
            
            Question question = new Question();
            question.setSourceId(source.getId());
            question.setCategoryId(0L);
            question.setTitle(title);
            question.setOriginalUrl(href.startsWith("http") ? href : buildDocUrl(source.getUrl(), href));
            question.setSortOrder(sortOrder++);
            question.setStatus(1);
            question.setViewCount(0);
            question.setPushCount(0);
            question.setDifficulty(1);
            
            questionMapper.insert(question);
            result.questionCount++;
        }
        
        // 如果没有解析到任何数据，至少保存页面标题
        if (sortOrder == 0) {
            String pageTitle = doc.title();
            if (!pageTitle.isEmpty() && !pageTitle.contains("404") && !pageTitle.contains("登录")) {
                Question question = new Question();
                question.setSourceId(source.getId());
                question.setCategoryId(0L);
                question.setTitle(pageTitle);
                question.setOriginalUrl(source.getUrl());
                question.setSortOrder(0);
                question.setStatus(1);
                question.setViewCount(0);
                question.setPushCount(0);
                question.setDifficulty(1);
                
                questionMapper.insert(question);
                result.questionCount++;
            }
        }
    }
    
    /**
     * 保存为单个题目
     */
    private void saveAsQuestion(QuestionSource source, Long categoryId, JSONObject doc) {
        Question question = new Question();
        question.setSourceId(source.getId());
        question.setCategoryId(categoryId != null ? categoryId : 0L);
        question.setTitle(doc.getStr("title", "未命名"));
        question.setContent(doc.getStr("body_html", doc.getStr("body", "")));
        question.setOriginalId(doc.getStr("id"));
        question.setOriginalUrl(source.getUrl());
        question.setSortOrder(0);
        question.setStatus(1);
        question.setViewCount(0);
        question.setPushCount(0);
        question.setDifficulty(1);
        
        questionMapper.insert(question);
    }
    
    /**
     * 构建文档URL
     * 语雀知识库URL格式: https://www.yuque.com/{用户名}/{知识库ID}/{文档ID}
     */
    private String buildDocUrl(String baseUrl, String docPath) {
        if (docPath == null || docPath.isEmpty()) {
            return baseUrl;
        }
        if (docPath.startsWith("http")) {
            return docPath;
        }
        
        // 解析基础URL，提取用户名和知识库ID
        // 例如: https://www.yuque.com/hollis666/xx04wa -> 需要保留完整路径
        try {
            java.net.URI uri = java.net.URI.create(baseUrl);
            java.net.URL url = uri.toURL();
            String path = url.getPath(); // /hollis666/xx04wa 或 /hollis666/xx04wa/
            
            // 移除末尾的斜杠
            if (path.endsWith("/")) {
                path = path.substring(0, path.length() - 1);
            }
            
            // 检查路径段数量
            String[] segments = path.split("/");
            // segments[0] = "", segments[1] = "hollis666", segments[2] = "xx04wa", segments[3] = 可能的文档ID
            
            String basePath;
            if (segments.length >= 3) {
                // 已经有用户名和知识库ID，使用前两段
                basePath = url.getProtocol() + "://" + url.getHost() + "/" + segments[1] + "/" + segments[2];
            } else if (segments.length == 2) {
                // 只有用户名，直接追加
                basePath = baseUrl;
            } else {
                basePath = baseUrl;
            }
            
            return basePath + "/" + docPath;
        } catch (Exception e) {
            log.warn("解析URL失败: {}, 使用简单拼接", baseUrl);
            // 降级处理：确保不会截断知识库ID
            if (baseUrl.endsWith("/")) {
                return baseUrl + docPath;
            }
            return baseUrl + "/" + docPath;
        }
    }
    
    /**
     * 抓取单篇文档内容
     * @param docUrl 文档URL
     * @param cookie Cookie
     * @return 文档HTML内容，失败返回null
     */
    private String fetchDocContent(String docUrl, String cookie) {
        try {
            String html = fetchPageWithCookie(docUrl, cookie);
            if (html == null || html.isEmpty()) {
                return null;
            }
            
            Document doc = Jsoup.parse(html);
            
            // 尝试从 __INITIAL_STATE__ 获取文档内容
            String script = extractInitialState(html);
            if (script != null) {
                try {
                    JSONObject json = JSONUtil.parseObj(script);
                    JSONObject docObj = json.getJSONObject("doc");
                    if (docObj != null) {
                        // 优先获取 body_html，其次 body
                        String bodyHtml = docObj.getStr("body_html");
                        if (StringUtils.hasText(bodyHtml)) {
                            return bodyHtml;
                        }
                        String body = docObj.getStr("body");
                        if (StringUtils.hasText(body)) {
                            return body;
                        }
                    }
                } catch (Exception e) {
                    log.debug("从JSON提取文档内容失败: {}", e.getMessage());
                }
            }
            
            // 降级：从HTML中提取文章内容
            // 语雀文章内容通常在这些选择器中
            Elements content = doc.select(".ne-viewer-body, .yuque-doc-content, .article-content, .lake-content");
            if (!content.isEmpty()) {
                return content.first().html();
            }
            
            // 再次降级：获取主要内容区域
            Elements main = doc.select("main, article, .main-content");
            if (!main.isEmpty()) {
                return main.first().html();
            }
            
            return null;
        } catch (Exception e) {
            log.warn("抓取文档内容失败: {}, 错误: {}", docUrl, e.getMessage());
            return null;
        }
    }
}
