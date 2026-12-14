package com.ssafy.tastesync.model.dao;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.ssafy.tastesync.model.dto.ContentType;
import com.ssafy.tastesync.model.dto.Gugun;
import com.ssafy.tastesync.model.dto.Sido;

/**
 * 시도·구군·관광지 유형 기준 코드 (설계 그림 3-15).
 */
@Mapper
public interface RegionDao {

    /** 시도 코드 순. */
    List<Sido> findSidos();

    /** 구군 코드 순. 없는 시도면 빈 목록. */
    List<Gugun> findGuguns(Integer sidoCode);

    /** 유형 코드 순. */
    List<ContentType> findContentTypes();

    boolean existsSido(Integer sidoCode);

    boolean existsGugun(@Param("sidoCode") Integer sidoCode, @Param("gugunCode") Integer gugunCode);
}
