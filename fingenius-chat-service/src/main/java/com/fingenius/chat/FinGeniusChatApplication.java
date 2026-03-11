package com.fingenius.chat;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync
public class FinGeniusChatApplication {

    public static void main(String[] args) {
        SpringApplication.run(FinGeniusChatApplication.class, args);
    }
}
