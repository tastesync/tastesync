package com.ssafy.tastesync.model.service.sync;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.ssafy.tastesync.model.dao.InterestTagMappingDao;
import com.ssafy.tastesync.model.dto.InterestTagMapping;
import com.ssafy.tastesync.model.dto.enums.InterestTag;

/** 3단계 → 2단계 → 1단계 순으로 처음 맞는 코드 하나 (명세 F14). */
@ExtendWith(MockitoExtension.class)
class TagClassifierTest {

    @Mock
    private InterestTagMappingDao interestTagMappingDao;
    @InjectMocks
    private TagClassifier tagClassifier;

    private static InterestTagMapping mapping(String code, String tag) {
        InterestTagMapping mapping = new InterestTagMapping();
        mapping.setLclsCode(code);
        mapping.setInterestTag(tag);
        return mapping;
    }

    @BeforeEach
    void setUp() {
        given(interestTagMappingDao.findAll()).willReturn(List.of(
                mapping("NA", "NATURE"), mapping("NA020900", "SEA"), mapping("FD", "RESTAURANT"),
                mapping("FD05", "CAFE"), mapping("XX", "UNKNOWN")));
        tagClassifier.loadRules();
    }

    @Test
    void level3BeforeLevel1() {
        assertThat(tagClassifier.classify("NA", "NA02", "NA020900")).containsExactly(InterestTag.SEA);
    }

    @Test
    void level2BeforeLevel1() {
        assertThat(tagClassifier.classify("FD", "FD05", "FD050100")).containsExactly(InterestTag.CAFE);
    }

    @Test
    void fallsBackToLevel1() {
        assertThat(tagClassifier.classify("NA", "NA01", "NA010100")).containsExactly(InterestTag.NATURE);
    }

    @Test
    void noMatchOrUnknownTag_isEmpty() {
        assertThat(tagClassifier.classify("AC", "AC01", null)).isEmpty();
        assertThat(tagClassifier.classify("XX", null, null)).isEmpty();
        assertThat(tagClassifier.classify(null, null, null)).isEmpty();
    }
}
