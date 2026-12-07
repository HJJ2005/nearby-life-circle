package com.hjj;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@MapperScan("com.hjj.mapper")
@EnableScheduling
public class NearbyCircleApplication {

    public static void main(String[] args) {
        SpringApplication.run(NearbyCircleApplication.class, args);
    }
}
