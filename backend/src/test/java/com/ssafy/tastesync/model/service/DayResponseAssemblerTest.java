package com.ssafy.tastesync.model.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.ssafy.tastesync.model.dto.TripDay;
import com.ssafy.tastesync.model.dto.TripItem;
import com.ssafy.tastesync.model.dto.response.DayResponse;

class DayResponseAssemblerTest {

    private final DayResponseAssembler assembler = new DayResponseAssembler();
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

    private TripItem item(Long itemId, Integer cost) {
        TripItem item = new TripItem();
        item.setItemId(itemId);
        item.setCost(cost);
        return item;
    }
}
