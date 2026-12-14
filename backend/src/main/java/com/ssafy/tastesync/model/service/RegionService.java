package com.ssafy.tastesync.model.service;

import java.util.List;

import com.ssafy.tastesync.model.dto.response.ContentTypeResponse;
import com.ssafy.tastesync.model.dto.response.GugunResponse;
import com.ssafy.tastesync.model.dto.response.SidoResponse;

/**
 * 관광지 검색 조건에 쓰는 기준 코드 (설계 그림 3-15). 로그인 없이, 페이징 없이.
 */
public interface RegionService {

    List<SidoResponse> getSidos();

    /** @throws com.ssafy.tastesync.common.BusinessException 없는 시도면 G002 */
    List<GugunResponse> getGuguns(Integer sidoCode);

    List<ContentTypeResponse> getContentTypes();
}
