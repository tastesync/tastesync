package com.ssafy.tastesync.model.dto.request;

import java.math.BigDecimal;
import java.time.LocalTime;

/**
 * 항목 추가·수정 요청이 함께 갖는 장소·일정 값. 서비스가 두 요청을 같은 코드로 항목에 옮기려고 둔다.
 * attractionNo 가 없으면 직접 입력한 항목이라 placeName 이 꼭 있어야 한다. 좌표는 둘 다 있거나 둘 다 없어야 한다.
 */
public interface ItemFields {

    Long attractionNo();

    String kakaoPlaceId();

    String placeName();

    String address();

    BigDecimal latitude();

    BigDecimal longitude();

    LocalTime visitTime();

    Integer stayMinutes();

    Integer cost();

    String memo();
}
