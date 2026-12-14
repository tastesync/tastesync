package com.ssafy.tastesync.model.service;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ssafy.tastesync.common.BusinessException;
import com.ssafy.tastesync.common.ResCode;
import com.ssafy.tastesync.model.dao.TripPreferenceDao;
import com.ssafy.tastesync.model.dto.TripPreference;
import com.ssafy.tastesync.model.dto.enums.InterestTag;
import com.ssafy.tastesync.model.dto.request.PreferenceRequest;
import com.ssafy.tastesync.model.dto.response.InterestTagResponse;
import com.ssafy.tastesync.model.dto.response.MemberPreferenceResponse;

import lombok.RequiredArgsConstructor;

/**
 * 동행자 선호 (설계 3.11, 4.17). 로그인한 참여자 본인의 선호만 저장한다. version 은 올리지 않는다.
 * 태그 1~3개와 목록에 없는 태그는 PreferenceRequest 검증이 C001 로 막는다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BasicPreferenceService implements PreferenceService {

    private final TripPreferenceDao tripPreferenceDao;
    private final TripAccessService tripAccessService;

    @Override
    public List<InterestTagResponse> getTags() {
        return Arrays.stream(InterestTag.values()).map(InterestTagResponse::from).toList();
    }

    @Override
    @Transactional
    public MemberPreferenceResponse saveMine(Long mno, Long tripId, PreferenceRequest request) {
        tripAccessService.requireMember(tripId, mno);
        tripPreferenceDao.upsert(TripPreference.of(tripId, mno, joinTags(request.interestTags())));
        return tripPreferenceDao.findByMembers(tripId).stream()
                .filter(row -> row.getMno().equals(mno))
                .findFirst()
                .map(MemberPreferenceResponse::from)
                .orElseThrow(() -> new BusinessException(ResCode.A004));
    }

    @Override
    public List<MemberPreferenceResponse> getAll(Long mno, Long tripId) {
        tripAccessService.requireMember(tripId, mno);
        return tripPreferenceDao.findByMembers(tripId).stream().map(MemberPreferenceResponse::from).toList();
    }

    /** 받은 순서대로 쉼표로 잇는다. 같은 태그를 두 번 보내면 C001 (가정: 설계에 없는 경우라 거절로 정함). */
    private static String joinTags(List<InterestTag> tags) {
        if (new HashSet<>(tags).size() != tags.size()) {
            throw new BusinessException(ResCode.C001);
        }
        return tags.stream().map(InterestTag::name).collect(Collectors.joining(","));
    }
}
