-- 面试题库推送系统 - 数据库初始化脚本
-- 兼容 MySQL 5.7+

-- 创建数据库（如果不存在）
CREATE DATABASE IF NOT EXISTS interview_push DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

USE interview_push;

-- 用户表
CREATE TABLE IF NOT EXISTS sys_user (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '用户ID',
    username VARCHAR(50) NOT NULL COMMENT '用户名',
    password VARCHAR(100) NOT NULL COMMENT '密码',
    nickname VARCHAR(50) COMMENT '昵称',
    email VARCHAR(100) COMMENT '邮箱（用于推送）',
    role VARCHAR(20) DEFAULT 'user' COMMENT '角色: admin/user',
    status TINYINT DEFAULT 1 COMMENT '状态: 0-禁用, 1-启用',
    created_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT DEFAULT 0 COMMENT '逻辑删除: 0-未删除, 1-已删除',
    UNIQUE KEY uk_username (username)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户表';

-- 初始化管理员账号（如果不存在）
INSERT IGNORE INTO sys_user (username, password, nickname, role) VALUES ('admin', 'admin', '管理员', 'admin');

-- 题库来源表
CREATE TABLE IF NOT EXISTS question_source (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '来源ID',
    name VARCHAR(100) NOT NULL COMMENT '题库名称',
    url VARCHAR(500) NOT NULL COMMENT '题库链接',
    source_type VARCHAR(20) DEFAULT 'yuque' COMMENT '来源类型: yuque/other',
    description VARCHAR(500) COMMENT '描述',
    cookie TEXT COMMENT '访问Cookie（用于需要登录的页面）',
    status TINYINT DEFAULT 1 COMMENT '状态: 0-禁用, 1-启用',
    sync_status TINYINT DEFAULT 0 COMMENT '同步状态: 0-未同步, 1-同步中, 2-已同步, 3-同步失败',
    sync_message VARCHAR(1000) COMMENT '同步结果消息（成功数量或错误信息）',
    last_sync_time DATETIME COMMENT '最后同步时间',
    created_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT DEFAULT 0 COMMENT '逻辑删除'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='题库来源表';

-- 分类表（对应语雀的文件夹）
CREATE TABLE IF NOT EXISTS question_category (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '分类ID',
    source_id BIGINT NOT NULL COMMENT '所属题库来源ID',
    parent_id BIGINT DEFAULT 0 COMMENT '父分类ID, 0表示顶级',
    name VARCHAR(100) NOT NULL COMMENT '分类名称',
    original_id VARCHAR(100) COMMENT '原始ID（语雀文档ID）',
    sort_order INT DEFAULT 0 COMMENT '排序',
    level INT DEFAULT 1 COMMENT '层级',
    status TINYINT DEFAULT 1 COMMENT '状态: 0-禁用, 1-启用',
    created_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT DEFAULT 0 COMMENT '逻辑删除',
    KEY idx_source_id (source_id),
    KEY idx_parent_id (parent_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='分类表';

-- 题目表
CREATE TABLE IF NOT EXISTS question (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '题目ID',
    source_id BIGINT NOT NULL COMMENT '所属题库来源ID',
    category_id BIGINT DEFAULT 0 COMMENT '所属分类ID',
    title VARCHAR(500) NOT NULL COMMENT '题目标题',
    content MEDIUMTEXT COMMENT '题目内容/答案',
    original_url VARCHAR(500) COMMENT '原始链接',
    original_id VARCHAR(100) COMMENT '原始ID',
    sort_order INT DEFAULT 0 COMMENT '排序',
    difficulty TINYINT DEFAULT 1 COMMENT '难度: 1-简单, 2-中等, 3-困难',
    view_count INT DEFAULT 0 COMMENT '查看次数',
    push_count INT DEFAULT 0 COMMENT '推送次数',
    last_push_time DATETIME COMMENT '最后推送时间',
    status TINYINT DEFAULT 1 COMMENT '状态: 0-禁用, 1-启用',
    created_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT DEFAULT 0 COMMENT '逻辑删除',
    KEY idx_source_id (source_id),
    KEY idx_category_id (category_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='题目表';

-- 推送记录表
CREATE TABLE IF NOT EXISTS push_record (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '记录ID',
    question_id BIGINT NOT NULL COMMENT '题目ID',
    user_id BIGINT COMMENT '用户ID',
    push_mode VARCHAR(20) COMMENT '推送模式: order/random',
    push_channel VARCHAR(20) COMMENT '推送渠道: web/email',
    push_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '推送时间',
    created_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    KEY idx_question_id (question_id),
    KEY idx_user_id (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='推送记录表';

-- 推送配置表
CREATE TABLE IF NOT EXISTS push_config (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '配置ID',
    user_id BIGINT NOT NULL COMMENT '用户ID',
    source_ids VARCHAR(500) COMMENT '选中的题库来源ID，逗号分隔',
    category_ids VARCHAR(500) COMMENT '选中的分类ID，逗号分隔',
    push_mode VARCHAR(20) DEFAULT 'order' COMMENT '推送模式: order-顺序/random-随机',
    current_index INT DEFAULT 0 COMMENT '当前推送位置（顺序模式）',
    email_enabled TINYINT DEFAULT 0 COMMENT '是否启用邮件推送: 0-否, 1-是',
    daily_count INT DEFAULT 3 COMMENT '每次推送题目数量',
    push_day_type VARCHAR(20) DEFAULT 'everyday' COMMENT '推送日期类型: everyday-每天, workday-工作日, weekend-周末',
    push_times VARCHAR(200) COMMENT '推送时间点，多个用逗号分隔，如: 09:00,12:00,18:00',
    smtp_config_id BIGINT COMMENT '选择的SMTP配置ID',
    receive_emails VARCHAR(500) COMMENT '接收邮箱列表，多个用逗号分隔',
    created_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    KEY idx_user_id (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='推送配置表';

-- 邮件配置表（支持多个SMTP配置）
CREATE TABLE IF NOT EXISTS email_config (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '配置ID',
    config_name VARCHAR(50) COMMENT '配置名称（如：163邮箱、QQ邮箱）',
    smtp_host VARCHAR(100) NOT NULL COMMENT 'SMTP服务器地址',
    smtp_port INT DEFAULT 465 COMMENT 'SMTP端口',
    smtp_user VARCHAR(100) NOT NULL COMMENT 'SMTP用户名/发件邮箱',
    smtp_pass VARCHAR(200) NOT NULL COMMENT 'SMTP密码/授权码',
    sender_name VARCHAR(50) COMMENT '发件人显示名称',
    use_ssl TINYINT DEFAULT 1 COMMENT '是否使用SSL: 0-否, 1-是',
    status TINYINT DEFAULT 1 COMMENT '状态: 0-禁用, 1-启用',
    created_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='邮件配置表';
