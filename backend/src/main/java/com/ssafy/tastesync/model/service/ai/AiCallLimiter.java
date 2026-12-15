package com.ssafy.tastesync.model.service.ai;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

import com.ssafy.tastesync.common.BusinessException;
import com.ssafy.tastesync.common.ResCode;
import com.ssafy.tastesync.config.AiProperties;

import lombok.RequiredArgsConstructor;

/**
 * 회원별 AI 하루 호출 한도 (설계 그림 3-21, 명세 F08 1번).
 * <ul>
 *   <li>서버 메모리에서 KST 날짜별로 센다. 서버를 다시 시작하면 초기화된다.</li>
 *   <li>대안 요청 1건을 1회로 센다. 형식 오류로 다시 호출한 것은 세지 않는다 (BasicAiPlanService 가 요청당 한 번만 부른다).</li>
 *   <li>통과한 뒤 후보 부족·AI 오류로 실패한 요청도 1회로 남는다 (5일차 안건 N4).</li>
 * </ul>
 */
@Component
@RequiredArgsConstructor
public class AiCallLimiter {

    private static final ZoneId KST = ZoneId.of("Asia/Seoul");

    private final AiProperties properties;
    private final Map<Long, Usage> usages = new ConcurrentHashMap<>();

    /**
     * 한 번 쓴다.
     *
     * @throws BusinessException 오늘 dailyLimit 회를 이미 썼으면 I005
     */
    public void acquire(Long mno) {
        LocalDate today = LocalDate.now(KST);
        usages.compute(mno, (key, usage) -> {
            int used = usage == null || !usage.date().equals(today) ? 0 : usage.count();
            if (used >= properties.dailyLimit()) {
                throw new BusinessException(ResCode.I005);
            }
            return new Usage(today, used + 1);
        });
    }

    private record Usage(LocalDate date, int count) {
    }
}
