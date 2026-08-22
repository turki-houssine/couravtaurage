package com.firstapp.courvoiturage;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
@ComponentScan(basePackages = {
        "com.firstapp.courvoiturage",
        "com.firstapp.courvoiturage.book"
})
@EnableAsync
public class CourvoiturageApplication {

    public static void main(String[] args) {
        SpringApplication.run(CourvoiturageApplication.class, args);
    }
}