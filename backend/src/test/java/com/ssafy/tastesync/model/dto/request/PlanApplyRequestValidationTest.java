package com.ssafy.tastesync.model.dto.request;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

/** 방장 확정 요청 값 검사 (6일차 안건 P1). 어기면 컨트롤러 @Valid 에서 C001 이 된다. */
class PlanApplyRequestValidationTest {

    private static final ValidatorFactory FACTORY = Validation.buildDefaultValidatorFactory();
    private final Validator validator = FACTORY.getValidator();

    @AfterAll
    static void close() {
        FACTORY.close();
    }

    @Test
    void fourToSixItems_valid() {
        assertThat(validator.validate(request(4))).isEmpty();
        assertThat(validator.validate(request(6))).isEmpty();
    }

    @Test
    void threeOrSevenItems_invalid() {
        assertThat(paths(request(3))).contains("items");
        assertThat(paths(request(7))).contains("items");
    }

    @Test
    void missingValues_invalid() {
        List<PlanApplyItem> items = new ArrayList<>(request(4).items());
        items.set(0, new PlanApplyItem(null, null, null));
        assertThat(paths(new PlanApplyRequest(null, items, null)))
                .contains("expectedVersion", "items[0].attractionNo", "items[0].visitTime", "items[0].stayMinutes");
        assertThat(paths(new PlanApplyRequest(3L, null, null))).contains("items");
    }

    @Test
    void zeroStayOrNegativeVersion_invalid() {
        List<PlanApplyItem> items = new ArrayList<>(request(4).items());
        items.set(1, new PlanApplyItem(202L, LocalTime.of(10, 0), 0));
        assertThat(paths(new PlanApplyRequest(-1L, items, null))).contains("expectedVersion", "items[1].stayMinutes");
    }

    private Set<String> paths(PlanApplyRequest request) {
        return validator.validate(request).stream().map(ConstraintViolation::getPropertyPath)
                .map(Object::toString).map(path -> path.replaceAll("\\.<list element>", ""))
                .collect(Collectors.toSet());
    }

    private static PlanApplyRequest request(int count) {
        List<PlanApplyItem> items = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            items.add(new PlanApplyItem(201L + i, LocalTime.of(9 + i, 0), 60));
        }
        return new PlanApplyRequest(3L, items, null);
    }
}
