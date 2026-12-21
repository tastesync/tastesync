package com.ssafy.tastesync.model.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.ssafy.tastesync.config.ValidationProperties;
import com.ssafy.tastesync.model.dto.TripDay;
import com.ssafy.tastesync.model.dto.TripItem;
import com.ssafy.tastesync.model.dto.enums.RuleCode;
import com.ssafy.tastesync.model.dto.enums.Severity;
import com.ssafy.tastesync.model.dto.enums.ValidationStatus;
import com.ssafy.tastesync.model.dto.response.DayResponse;
import com.ssafy.tastesync.model.dto.response.ScheduleItem;
import com.ssafy.tastesync.model.dto.response.ValidationIssue;
import com.ssafy.tastesync.model.dto.response.ValidationResult;
import com.ssafy.tastesync.model.service.route.TravelTimes;

class DayResponseAssemblerTest {

    /** 넘겨받은 항목을 기억하고, 정해 둔 결과를 돌려주는 검진 대역. */
    private final List<ScheduleItem> validated = new ArrayList<>();
    private ValidationResult validationResult = new ValidationResult(ValidationStatus.PASS, List.of());
    private final DayResponseAssembler assembler = new DayResponseAssembler(items -> {
        validated.addAll(items);
        return validationResult;
    }, new TravelTimes((a, b, c, d) -> 1500, new ValidationProperties(30, 12)));
    private final TripDay day = TripDay.of(10L, 1, LocalDate.of(2026, 12, 24));

    @Test
    void assemble_someCostMissing_sumsKnownCostAndFlagsUnknown() {
        DayResponse response = assembler.assemble(day, List.of(item(1L, 5000), item(2L, null), item(3L, 0)));

        assertThat(response.totalCost()).isEqualTo(5000);
        assertThat(response.hasUnknownCost()).isTrue();
        assertThat(response.items()).extracting("itemId").containsExactly(1L, 2L, 3L);
    }

    @Test
    void assemble_noItems_zeroCostAndNoUnknown() {
        DayResponse response = assembler.assemble(day, List.of());

        assertThat(response.totalCost()).isZero();
        assertThat(response.hasUnknownCost()).isFalse();
        assertThat(response.dayNo()).isEqualTo(1);
    }

    @Test
    void assemble_passesItemsInOrderToValidationAndAttachesResult() {
        validationResult = new ValidationResult(ValidationStatus.HAS_ERRORS,
                List.of(new ValidationIssue(RuleCode.TIME_OVERLAP, Severity.ERROR, 2, "겹침")));
        TripItem first = item(1L, 5000);
        first.setSortOrder(1);
        TripItem second = item(2L, null);
        second.setSortOrder(2);

        DayResponse response = assembler.assemble(day, List.of(first, second));

        assertThat(validated).extracting(ScheduleItem::itemId, ScheduleItem::sortOrder)
                .containsExactly(tuple(1L, 1), tuple(2L, 2));
        assertThat(response.validation()).isSameAs(validationResult);
    }

    @Test
    void assemble_noItems_validatesEmptyList() {
        DayResponse response = assembler.assemble(day, List.of());

        assertThat(validated).isEmpty();
        assertThat(response.validation().status()).isEqualTo(ValidationStatus.PASS);
    }

    @Test
    void assemble_travelMinutesFromPrevious_firstAndNoCoordinatesNull() {
        TripItem first = located(1L);
        TripItem second = located(2L);
        TripItem noCoordinates = item(3L, 0);
        TripItem fourth = located(4L);

        DayResponse response = assembler.assemble(day, List.of(first, second, noCoordinates, fourth));

        // 자동차 1500초 = 25분. 좌표 없는 항목 앞뒤 구간은 모름(null)
        assertThat(response.travelMinutes()).containsExactly(null, 25, null, null);
    }

    private TripItem located(Long itemId) {
        TripItem item = item(itemId, 0);
        item.setLatitude(new BigDecimal("33.5"));
        item.setLongitude(new BigDecimal("126.5").add(BigDecimal.valueOf(itemId)));
        return item;
    }

    private TripItem item(Long itemId, Integer cost) {
        TripItem item = new TripItem();
        item.setItemId(itemId);
        item.setCost(cost);
        return item;
    }
}
