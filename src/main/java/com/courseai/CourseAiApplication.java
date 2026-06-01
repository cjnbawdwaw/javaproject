package com.courseai;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@MapperScan("com.courseai.module.**.mapper")
@EnableAsync
@EnableScheduling
public class CourseAiApplication {

    public static void main(String[] args) {
        SpringApplication.run(CourseAiApplication.class, args);
        System.out.println("""

                ╔══════════════════════════════════════════╗
                ║    课讯智答 CourseAI Q&A  启动成功!       ║
                ║    http://localhost:8080/api              ║
                ╚══════════════════════════════════════════╝
                """);
    }
}
