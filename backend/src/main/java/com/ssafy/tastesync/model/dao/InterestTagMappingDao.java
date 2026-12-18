package com.ssafy.tastesync.model.dao;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;

import com.ssafy.tastesync.model.dto.InterestTagMapping;

/** interest_tag_mappings 분류-태그 대응표 (설계 그림 3-17, F14). */
@Mapper
public interface InterestTagMappingDao {

    List<InterestTagMapping> findAll();
}
