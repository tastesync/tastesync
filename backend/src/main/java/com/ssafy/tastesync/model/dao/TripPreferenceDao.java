package com.ssafy.tastesync.model.dao;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;

import com.ssafy.tastesync.model.dto.MemberPreferenceRow;
import com.ssafy.tastesync.model.dto.TripPreference;

/**
 * 동행자 선호 (설계 그림 3-19).
 */
@Mapper
public interface TripPreferenceDao {

    /** 처음이면 추가하고, 이미 있으면 태그를 바꾼다. */
    int upsert(TripPreference preference);

    /** 참여자 전원. 참여자를 기준으로 LEFT JOIN 해 입력하지 않은 사람도 넣는다. 참여 시각 순. (AI 후보 선정도 사용) */
    List<MemberPreferenceRow> findByMembers(Long tripId);
}
