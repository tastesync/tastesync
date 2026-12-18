package com.ssafy.tastesync.model.dao;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.ssafy.tastesync.model.dto.Attraction;
import com.ssafy.tastesync.model.dto.request.AttractionSearchRequest;

/**
 * 관광지 (설계 그림 3-15). findByContentId·insertFromApi·updateFromApi 는 F14(7일차)에서 더한다.
 */
@Mapper
public interface AttractionDao {

    /**
     * 검색 한 페이지. 관광지 번호 오름차순. 조건 값이 null 이면 그 조건은 쓰지 않는다.
     * @param condition 서비스가 page·size·keyword 를 정리한 조건. keyword 는 LIKE '%keyword%'
     * @param offset    (page - 1) * size
     */
    List<Attraction> findPage(@Param("condition") AttractionSearchRequest condition, @Param("offset") int offset);

    /** findPage 와 같은 조건의 전체 개수. */
    long count(@Param("condition") AttractionSearchRequest condition);

    /** 없으면 null. */
    Attraction findByNo(Long attractionNo);

    /** 시범 지역 데이터(체류 시간·태그)가 채워진 관광지. AI 후보 선정(F08)에서 쓴다. */
    List<Attraction> findTagged(Integer sidoCode);

    /** 소개가 비어 있을 때만 채운다. 이미 있으면 0. */
    int updateOverview(@Param("attractionNo") Long attractionNo, @Param("overview") String overview);

    /** content_id 로 찾는다. 없으면 null (F14 동기화). */
    Attraction findByContentId(Integer contentId);

    /** 관광공사에서 새로 받은 관광지. attractionNo 를 채운다 (F14). */
    int insertFromApi(Attraction attraction);

    /**
     * content_id 가 같은 관광지를 관광공사 값으로 갱신한다 (F14).
     * sidoCode 가 null 이면 지역은 그대로 둔다. tag_source 가 MANUAL 인 행은 태그를 바꾸지 않고, 나머지는 AUTO 로 다시 매긴다.
     * 소개, 체류 시간, 비용은 건드리지 않는다.
     */
    int updateFromApi(Attraction attraction);
}
