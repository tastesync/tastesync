package com.ssafy.tastesync.model.service.ai;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import com.ssafy.tastesync.model.dto.enums.InterestTag;
import com.ssafy.tastesync.model.service.ai.dto.AiPlanInput;
import com.ssafy.tastesync.model.service.ai.dto.AnonymousPreference;
import com.ssafy.tastesync.model.service.ai.dto.Candidate;

/** AI 테스트용 후보. 번호는 101 부터. */
final class AiTestData {

    private AiTestData() {
    }

    static List<Candidate> candidates(int count) {
        List<Candidate> list = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            long no = 101 + i;
            list.add(new Candidate(no, "장소" + no, List.of(InterestTag.SEA), 60, 5000,
                    new BigDecimal("33.4996"), new BigDecimal("126.5312")));
        }
        return list;
    }

    static AiPlanInput input(int count) {
        return new AiPlanInput(candidates(count), List.of(new AnonymousPreference(List.of(InterestTag.SEA))));
    }
}
