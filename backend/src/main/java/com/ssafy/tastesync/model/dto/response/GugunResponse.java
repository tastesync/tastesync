package com.ssafy.tastesync.model.dto.response;

import com.ssafy.tastesync.model.dto.Gugun;

public record GugunResponse(Integer gugunCode, String gugunName) {

    public static GugunResponse from(Gugun gugun) {
        return new GugunResponse(gugun.getGugunCode(), gugun.getGugunName());
    }
}
