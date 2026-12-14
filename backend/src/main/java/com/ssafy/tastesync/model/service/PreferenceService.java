package com.ssafy.tastesync.model.service;

import java.util.List;

import com.ssafy.tastesync.model.dto.request.PreferenceRequest;
import com.ssafy.tastesync.model.dto.response.InterestTagResponse;
import com.ssafy.tastesync.model.dto.response.MemberPreferenceResponse;

/**
 * F07 동행자 선호 (설계 그림 3-19). 저장해도 여행 version 은 올리지 않는다.
 */
public interface PreferenceService {

    /** InterestTag 9개. 로그인 없이 쓴다. */
    List<InterestTagResponse> getTags();

    /**
     * 내 관심 분야 1~3개를 저장한다. 처음이면 추가, 있으면 바꾼다.
     * @throws com.ssafy.tastesync.common.BusinessException 여행이 없으면 T001, 참여자가 아니면 A004, 같은 태그 중복이면 C001
     */
    MemberPreferenceResponse saveMine(Long mno, Long tripId, PreferenceRequest request);

    /**
     * 참여자 전원의 관심 분야. 입력하지 않은 사람은 submitted=false.
     * @throws com.ssafy.tastesync.common.BusinessException 여행이 없으면 T001, 참여자가 아니면 A004
     */
    List<MemberPreferenceResponse> getAll(Long mno, Long tripId);
}
