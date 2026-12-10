package com.ssafy.tastesync.config;

import java.nio.file.Path;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 로컬 개발에서만 저장한 사진을 /uploads/{상대 경로} 로 내려준다. 운영에서는 nginx 가 제공한다.
 * DB 에는 upload.dir 기준 상대 경로만 저장한다.
 */
@Configuration
@Profile("local")
public class LocalUploadConfig implements WebMvcConfigurer {

    private final String uploadDir;

    public LocalUploadConfig(@Value("${upload.dir}") String uploadDir) {
        this.uploadDir = uploadDir;
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String location = Path.of(uploadDir).toAbsolutePath().normalize().toUri().toString();
        if (!location.endsWith("/")) {
            location += "/";
        }
        registry.addResourceHandler("/uploads/**").addResourceLocations(location);
    }
}
