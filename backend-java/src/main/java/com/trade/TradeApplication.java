package com.trade;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 校园二手交易智能助手 - 后端启动类
 * <p>
 * 包名 com.trade，采用 jakarta.* 命名空间（Spring Boot 3.x）。
 * 扫描 com.trade.mapper 包下所有注解式 Mapper。
 */
@SpringBootApplication
@MapperScan("com.trade.mapper")
public class TradeApplication {

    public static void main(String[] args) {
        SpringApplication.run(TradeApplication.class, args);
    }
}
