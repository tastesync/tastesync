package com.ssafy.tastesync.model.service;

import com.ssafy.tastesync.common.PageResponse;
import com.ssafy.tastesync.model.dto.request.AttractionSearchRequest;
import com.ssafy.tastesync.model.dto.response.AttractionDetailResponse;
import com.ssafy.tastesync.model.dto.response.AttractionReference;
import com.ssafy.tastesync.model.dto.response.AttractionSummaryResponse;

/**
 * F02 관광지 조회 (설계 그림 3-15). 로그인 없이 쓴다.
 * A 를 호출하지 않는다 (A 의 일정 편집이 getReference 를 부르므로 순환 참조를 막는다).
 */
public interface AttractionService {

    /**
     * 시도·구군·유형·이름 키워드로 찾는다. 페이지 크기는 최대 50 (넘으면 50).
     * @throws com.ssafy.tastesync.common.BusinessException 구군만 왔거나 없는 지역 코드면 G002, 시도가 없으면 C001
     */
    PageResponse<AttractionSummaryResponse> search(AttractionSearchRequest condition);

    /**
     * 상세. 소개가 비어 있으면 관광공사 API 에서 받아 저장한다. 받지 못해도 오류 없이 소개 없이 돌려준다.
     * @throws com.ssafy.tastesync.common.BusinessException 없는 관광지면 G001
     */
    AttractionDetailResponse getDetail(Long attractionNo);

    /**
     * 일정 저장에 쓸 장소명·주소·좌표·기본 체류 시간·추정 비용. (A 제공용)
     * @throws com.ssafy.tastesync.common.BusinessException 없는 관광지면 G001
     */
    AttractionReference getReference(Long attractionNo);
}
