package com.ssafy.tastesync.model.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ssafy.tastesync.common.BusinessException;
import com.ssafy.tastesync.common.ResCode;
import com.ssafy.tastesync.model.dao.RegionDao;
import com.ssafy.tastesync.model.dto.response.ContentTypeResponse;
import com.ssafy.tastesync.model.dto.response.GugunResponse;
import com.ssafy.tastesync.model.dto.response.SidoResponse;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BasicRegionService implements RegionService {

    private final RegionDao regionDao;

    @Override
    public List<SidoResponse> getSidos() {
        return regionDao.findSidos().stream().map(SidoResponse::from).toList();
    }

    /** 관광지 조회와 같은 흐름이라 없는 시도는 G002 다 (설계 4.15). */
    @Override
    public List<GugunResponse> getGuguns(Integer sidoCode) {
        if (!regionDao.existsSido(sidoCode)) {
            throw new BusinessException(ResCode.G002);
        }
        return regionDao.findGuguns(sidoCode).stream().map(GugunResponse::from).toList();
    }

    @Override
    public List<ContentTypeResponse> getContentTypes() {
        return regionDao.findContentTypes().stream().map(ContentTypeResponse::from).toList();
    }
}
