package com.ssafy.tastesync.model.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.ssafy.tastesync.common.BusinessException;
import com.ssafy.tastesync.common.ResCode;
import com.ssafy.tastesync.model.dao.TripPreferenceDao;
import com.ssafy.tastesync.model.dto.MemberPreferenceRow;
import com.ssafy.tastesync.model.dto.TripPreference;
import com.ssafy.tastesync.model.dto.enums.InterestTag;
import com.ssafy.tastesync.model.dto.request.PreferenceRequest;
import com.ssafy.tastesync.model.dto.response.InterestTagResponse;
import com.ssafy.tastesync.model.dto.response.MemberPreferenceResponse;

import jakarta.validation.Validation;
import jakarta.validation.Validator;

/**
 * 선호 저장은 version 을 올리지 않는다: 이 서비스는 TripVersionService 를 아예 주입받지 않는다.
 * 태그 개수(1~3)는 PreferenceRequest 검증이 막는다. 목록에 없는 태그는 JSON 변환에서 막힌다 (수동 확인).
 */
@ExtendWith(MockitoExtension.class)
class BasicPreferenceServiceTest {

    private static final Long TRIP_ID = 10L;
    private static final Long MNO = 1L;
    private static final Validator VALIDATOR = Validation.buildDefaultValidatorFactory().getValidator();

    @Mock
    private TripPreferenceDao tripPreferenceDao;
    @Mock
    private TripAccessService tripAccessService;

    @InjectMocks
    private BasicPreferenceService preferenceService;

    @Test
    void getTags_returnsNineCodesAndLabels() {
        List<InterestTagResponse> tags = preferenceService.getTags();

        assertThat(tags).hasSize(9);
        assertThat(tags.get(0)).isEqualTo(new InterestTagResponse(InterestTag.NATURE, "자연"));
        assertThat(tags).extracting(InterestTagResponse::code).contains(InterestTag.NIGHT_VIEW);
    }

    @Test
    void saveMine_valid_upsertsCsvInRequestOrder() {
        given(tripPreferenceDao.findByMembers(TRIP_ID)).willReturn(List.of(
                row(2L, "참여자", null), row(MNO, "방장", "CAFE,SEA")));

        MemberPreferenceResponse saved = preferenceService.saveMine(MNO, TRIP_ID, request(InterestTag.CAFE, InterestTag.SEA));

        ArgumentCaptor<TripPreference> captor = ArgumentCaptor.forClass(TripPreference.class);
        verify(tripPreferenceDao).upsert(captor.capture());
        assertThat(captor.getValue().getTripId()).isEqualTo(TRIP_ID);
        assertThat(captor.getValue().getMno()).isEqualTo(MNO);
        assertThat(captor.getValue().getInterestTags()).isEqualTo("CAFE,SEA");
        verify(tripAccessService).requireMember(TRIP_ID, MNO);
        assertThat(saved).isEqualTo(new MemberPreferenceResponse(MNO, "방장", List.of(InterestTag.CAFE, InterestTag.SEA), true));
    }

    @Test
    void saveMine_duplicateTag_throwsC001() {
        assertCode(() -> preferenceService.saveMine(MNO, TRIP_ID, request(InterestTag.SEA, InterestTag.SEA)), ResCode.C001);
        verify(tripPreferenceDao, never()).upsert(any());
    }

    @Test
    void saveMine_notMember_throwsA004AndSavesNothing() {
        given(tripAccessService.requireMember(TRIP_ID, MNO)).willThrow(new BusinessException(ResCode.A004));

        assertCode(() -> preferenceService.saveMine(MNO, TRIP_ID, request(InterestTag.SEA)), ResCode.A004);
        verifyNoInteractions(tripPreferenceDao);
    }

    @Test
    void request_oneToThreeTags_only() {
        assertThat(VALIDATOR.validate(request(InterestTag.SEA))).isEmpty();
        assertThat(VALIDATOR.validate(request(InterestTag.SEA, InterestTag.CAFE, InterestTag.RESTAURANT))).isEmpty();

        assertThat(VALIDATOR.validate(request(InterestTag.SEA, InterestTag.CAFE, InterestTag.RESTAURANT,
                InterestTag.NATURE))).isNotEmpty();
        assertThat(VALIDATOR.validate(new PreferenceRequest(List.of()))).isNotEmpty();
        assertThat(VALIDATOR.validate(new PreferenceRequest(null))).isNotEmpty();
        List<InterestTag> withNull = new ArrayList<>();
        withNull.add(null);
        assertThat(VALIDATOR.validate(new PreferenceRequest(withNull))).isNotEmpty();
    }

    @Test
    void getAll_includesNotSubmitted() {
        given(tripPreferenceDao.findByMembers(TRIP_ID)).willReturn(List.of(
                row(MNO, "방장", "SEA,CAFE"), row(2L, "참여자", null)));

        List<MemberPreferenceResponse> all = preferenceService.getAll(MNO, TRIP_ID);

        verify(tripAccessService).requireMember(TRIP_ID, MNO);
        assertThat(all).extracting(MemberPreferenceResponse::submitted).containsExactly(true, false);
        assertThat(all).extracting(MemberPreferenceResponse::mno).containsExactly(MNO, 2L);
        assertThat(all.get(1).name()).isEqualTo("참여자");
        assertThat(all.get(1).interestTags()).isEmpty();
    }

    @Test
    void getAll_notMember_throwsA004() {
        given(tripAccessService.requireMember(TRIP_ID, MNO)).willThrow(new BusinessException(ResCode.A004));

        assertCode(() -> preferenceService.getAll(MNO, TRIP_ID), ResCode.A004);
        verifyNoInteractions(tripPreferenceDao);
    }

    private static PreferenceRequest request(InterestTag... tags) {
        return new PreferenceRequest(Arrays.asList(tags));
    }

    private static MemberPreferenceRow row(Long mno, String name, String tags) {
        MemberPreferenceRow row = new MemberPreferenceRow();
        row.setMno(mno);
        row.setName(name);
        row.setInterestTags(tags);
        return row;
    }

    private static void assertCode(Runnable call, ResCode code) {
        assertThatThrownBy(call::run).isInstanceOf(BusinessException.class)
                .extracting("resCode").isEqualTo(code);
    }
}
