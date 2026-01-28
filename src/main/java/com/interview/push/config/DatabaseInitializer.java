package com.interview.push.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;

/**
 * 数据库初始化器
 * 启动时自动检测并创建数据库和表
 */
@Slf4j
@Component
public class DatabaseInitializer implements CommandLineRunner {
    
    private final DataSource dataSource;
    
    public DatabaseInitializer(DataSource dataSource) {
        this.dataSource = dataSource;
    }
    
    @Override
    public void run(String... args) throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            // 检查 sys_user 表是否存在
            boolean tableExists = checkTableExists(connection, "sys_user");
            
            if (!tableExists) {
                log.info("检测到数据库表不存在，开始初始化...");
                initializeDatabase();
                log.info("数据库初始化完成！");
            } else {
                log.info("数据库表已存在，跳过初始化");
            }
        } catch (Exception e) {
            log.error("数据库初始化失败", e);
            throw e;
        }
    }
    
    /**
     * 检查表是否存在
     */
    private boolean checkTableExists(Connection connection, String tableName) {
        try (Statement stmt = connection.createStatement()) {
            ResultSet rs = stmt.executeQuery(
                "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() AND table_name = '" + tableName + "'"
            );
            if (rs.next()) {
                return rs.getInt(1) > 0;
            }
        } catch (Exception e) {
            log.warn("检查表存在性失败: {}", e.getMessage());
        }
        return false;
    }
    
    /**
     * 初始化数据库
     */
    private void initializeDatabase() {
        try {
            ResourceDatabasePopulator populator = new ResourceDatabasePopulator();
            populator.addScript(new ClassPathResource("db/schema.sql"));
            populator.setSeparator(";");
            populator.execute(dataSource);
        } catch (Exception e) {
            log.error("执行初始化脚本失败", e);
            throw new RuntimeException("数据库初始化失败: " + e.getMessage());
        }
    }
}
