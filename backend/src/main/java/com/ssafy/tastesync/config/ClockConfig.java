package com.ssafy.tastesync.config;

import java.time.Clock;
import java.time.ZoneId;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 서버의 현재 시각. 모든 시각은 KST 로 다룬다. 테스트는 Clock.fixed 로 바꿔 넣는다.
 * (F06 초대 코드 만료 판단에 쓴다)
 */
@Configuration
public class ClockConfig {

    @Bean
    public Clock clock() {
        return Clock.system(ZoneId.of("Asia/Seoul"));
    }
}
