package com.interview.push;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.env.Environment;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.net.InetAddress;

/**
 * 面试题推送系统启动类
 */
@Slf4j
@SpringBootApplication
@EnableScheduling
public class PushApplication {
    
    private final Environment environment;
    
    public PushApplication(Environment environment) {
        this.environment = environment;
    }
    
    public static void main(String[] args) {
        SpringApplication.run(PushApplication.class, args);
    }
    
    @EventListener(ApplicationReadyEvent.class)
    public void onApplicationReady() {
        try {
            String port = environment.getProperty("server.port", "8080");
            String host = InetAddress.getLocalHost().getHostAddress();
            
            log.info("\n----------------------------------------------------------\n" +
                    "\t面试题推送系统启动成功!\n" +
                    "\t本地访问: \thttp://localhost:{}\n" +
                    "\t外部访问: \thttp://{}:{}\n" +
                    "\t登录页面: \thttp://localhost:{}/login\n" +
                    "----------------------------------------------------------",
                    port, host, port, port);
        } catch (Exception e) {
            String port = environment.getProperty("server.port", "8080");
            log.info("\n----------------------------------------------------------\n" +
                    "\t面试题推送系统启动成功!\n" +
                    "\t访问地址: \thttp://localhost:{}\n" +
                    "\t登录页面: \thttp://localhost:{}/login\n" +
                    "----------------------------------------------------------",
                    port, port);
        }
    }
}
