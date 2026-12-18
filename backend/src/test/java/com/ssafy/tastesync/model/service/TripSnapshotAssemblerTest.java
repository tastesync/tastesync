package com.ssafy.tastesync.model.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.ssafy.tastesync.common.BusinessException;
import com.ssafy.tastesync.common.ResCode;
import com.ssafy.tastesync.model.dao.TripDao;
import com.ssafy.tastesync.model.dao.TripDayDao;
import com.ssafy.tastesync.model.dao.TripItemDao;
import com.ssafy.tastesync.model.dto.Trip;
import com.ssafy.tastesync.model.dto.TripDay;
import com.ssafy.tastesync.model.dto.TripItem;
import com.ssafy.tastesync.model.dto.response.SnapshotDay;
import com.ssafy.tastesync.model.dto.response.SnapshotPlace;
import com.ssafy.tastesync.model.dto.response.TripSnapshot;

import tools.jackson.databind.json.JsonMapper;

@ExtendWith(MockitoExtension.class)
class TripSnapshotAssemblerTest {

    private static final ZoneId KST = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 18, 15, 30, 12, 345_000_000);
    private static final LocalDate START = LocalDate.of(2026, 12, 24);
    private static final Long TRIP_ID = 10L;

    @Mock
    private TripDao tripDao;
    @Mock
    private TripDayDao tripDayDao;
    @Mock
    private TripItemDao tripItemDao;

    private TripSnapshotAssembler assembler;

    @BeforeEach
    void setUp() {
        assembler = new TripSnapshotAssembler(tripDao, tripDayDao, tripItemDao,
                Clock.fixed(NOW.atZone(KST).toInstant(), KST));
    }

    @Test
    void assemble_copiesDaysAndPlacesInOrder_keepsEmptyDay() {
        givenTrip();

        TripSnapshot snapshot = assembler.assemble(TRIP_ID);

        assertThat(snapshot.title()).isEqualTo("제주 여행");
        assertThat(snapshot.startDate()).isEqualTo(START);
        assertThat(snapshot.endDate()).isEqualTo(START.plusDays(1));
        assertThat(snapshot.capturedAt()).isEqualTo(NOW.withNano(0));
        assertThat(snapshot.days()).extracting(SnapshotDay::dayNo).containsExactly(1, 2);
        assertThat(snapshot.days().get(0).places()).extracting(SnapshotPlace::placeName)
                .containsExactly("해안 산책로", "바다 앞 카페");
        assertThat(snapshot.days().get(1).places()).isEmpty();
    }

    @Test
    void assemble_json_hasNoPrivateValuesAndReadsBackSame() {
        givenTrip();
        JsonMapper jsonMapper = JsonMapper.builder().build();

        TripSnapshot snapshot = assembler.assemble(TRIP_ID);
        String json = jsonMapper.writeValueAsString(snapshot);

        assertThat(json).contains("\"visitTime\":\"09:30\"")
                .doesNotContain("비밀 메모", "memo", "cost", "77777", "kakao", "attractionNo", "tripId", "budget");
        assertThat(jsonMapper.readValue(json, TripSnapshot.class)).isEqualTo(snapshot);
    }

    @Test
    void assemble_noTrip_throwsT001() {
        assertThatThrownBy(() -> assembler.assemble(TRIP_ID))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getResCode()).isEqualTo(ResCode.T001));
    }

    private void givenTrip() {
        given(tripDao.findById(TRIP_ID))
                .willReturn(Trip.newTrip(1L, "제주 여행", START, START.plusDays(1), 39, 500000));
        given(tripDayDao.findByTripId(TRIP_ID)).willReturn(List.of(day(100L, 1), day(101L, 2)));
        given(tripItemDao.findByTripId(TRIP_ID)).willReturn(List.of(
                item(100L, 1, "해안 산책로", LocalTime.of(9, 30)), item(100L, 2, "바다 앞 카페", null)));
    }

    private static TripDay day(Long dayId, int dayNo) {
        TripDay day = TripDay.of(TRIP_ID, dayNo, START.plusDays(dayNo - 1L));
        day.setDayId(dayId);
        return day;
    }

    private static TripItem item(Long dayId, int sortOrder, String placeName, LocalTime visitTime) {
        TripItem item = new TripItem();
        item.setDayId(dayId);
        item.setSortOrder(sortOrder);
        item.setPlaceName(placeName);
        item.setAddress("제주시");
        item.setLatitude(new BigDecimal("33.4581111"));
        item.setLongitude(new BigDecimal("126.9425000"));
        item.setVisitTime(visitTime);
        item.setCost(77777);
        item.setMemo("비밀 메모");
        item.setKakaoPlaceId("kakao-1");
        return item;
    }
}
