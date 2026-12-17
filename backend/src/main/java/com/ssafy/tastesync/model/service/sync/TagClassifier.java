package com.ssafy.tastesync.model.service.sync;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.ssafy.tastesync.model.dao.InterestTagMappingDao;
import com.ssafy.tastesync.model.dto.InterestTagMapping;
import com.ssafy.tastesync.model.dto.enums.InterestTag;

import lombok.RequiredArgsConstructor;

/**
 * 분류체계 코드 → 관심 분야 태그 (설계 그림 3-17, 명세 F14 태그 자동 분류).
 * 실행 시작 때 loadRules() 로 대응표를 한 번 읽는다. 3단계 → 2단계 → 1단계 순으로 처음 맞는 코드 하나를 쓴다.
 * 맞는 코드가 없으면 빈 목록(태그를 비운다). MANUAL 행을 건드리지 않는 일은 저장(updateFromApi)이 한다.
 */
@Component
@RequiredArgsConstructor
public class TagClassifier {

    private final InterestTagMappingDao interestTagMappingDao;

    private volatile Map<String, InterestTag> rules = Map.of();

    /** 대응표를 다시 읽는다. 모르는 태그 이름은 건너뛴다. */
    public void loadRules() {
        rules = interestTagMappingDao.findAll().stream()
                .filter(mapping -> InterestTag.fromCsv(mapping.getInterestTag()).size() == 1)
                .collect(Collectors.toUnmodifiableMap(InterestTagMapping::getLclsCode,
                        mapping -> InterestTag.fromCsv(mapping.getInterestTag()).getFirst(), (first, second) -> first));
    }

    public List<InterestTag> classify(String lclsSystm1, String lclsSystm2, String lclsSystm3) {
        for (String code : new String[] {lclsSystm3, lclsSystm2, lclsSystm1}) {
            InterestTag tag = code == null ? null : rules.get(code);
            if (tag != null) {
                return List.of(tag);
            }
        }
        return List.of();
    }
}
