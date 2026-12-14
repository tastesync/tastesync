package com.ssafy.tastesync.model.dto.response;

import com.ssafy.tastesync.model.dto.Sido;

public record SidoResponse(Integer sidoCode, String sidoName) {

    public static SidoResponse from(Sido sido) {
        return new SidoResponse(sido.getSidoCode(), sido.getSidoName());
    }
}
