package com.ssafy.tastesync;

import java.util.TimeZone;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class TastesyncApplication {

    public static void main(String[] args) {
        // 모든 시각은 KST 기준으로 저장하고 응답한다. (JVM·MySQL·JDBC 세 곳을 Asia/Seoul 로 맞춘다)
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Seoul"));
        SpringApplication.run(TastesyncApplication.class, args);
    }
}
