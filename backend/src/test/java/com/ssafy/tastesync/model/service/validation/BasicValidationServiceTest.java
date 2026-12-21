package com.ssafy.tastesync.model.service.validation;

import static com.ssafy.tastesync.model.service.validation.ValidationFixtures.BASE_LAT;
import static com.ssafy.tastesync.model.service.validation.ValidationFixtures.BASE_LNG;
import static com.ssafy.tastesync.model.service.validation.ValidationFixtures.PROPERTIES;
import static com.ssafy.tastesync.model.service.validation.ValidationFixtures.item;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.ssafy.tastesync.model.dto.enums.RuleCode;
import com.ssafy.tastesync.model.dto.enums.ValidationStatus;
import com.ssafy.tastesync.model.dto.response.ValidationIssue;
import com.ssafy.tastesync.model.dto.response.ValidationResult;
import com.ssafy.tastesync.model.service.route.FakeRouteGateway;
import com.ssafy.tastesync.model.service.route.TravelTimes;

class BasicValidationServiceTest {

    private final BasicValidationService service = new BasicValidationService(List.of(
            new DayLengthRule(PROPERTIES), new TravelTimeRule(new TravelTimes(new FakeRouteGateway(), PROPERTIES)), new TimeOverlapRule(), new TimeMissingRule()));

    @Test
    void validateDay_emptyOrNull_pass() {
        assertThat(service.validateDay(List.of())).isEqualTo(new ValidationResult(ValidationStatus.PASS, List.of()));
        assertThat(service.validateDay(null).status()).isEqualTo(ValidationStatus.PASS);
    }

    @Test
    void validateDay_noProblem_pass() {
        ValidationResult result = service.validateDay(List.of(item(1, "10:00", 90), item(2, "11:30", 60)));

        assertThat(result.status()).isEqualTo(ValidationStatus.PASS);
        assertThat(result.issues()).isEmpty();
    }

    @Test
    void validateDay_onlyWarnings_hasWarnings() {
        ValidationResult result = service.validateDay(List.of(item(1, "10:00", 90), item(2, null, 60)));

        assertThat(result.status()).isEqualTo(ValidationStatus.HAS_WARNINGS);
        assertThat(result.issues()).extracting(ValidationIssue::ruleCode).containsExactly(RuleCode.TIME_MISSING);
    }

    @Test
    void validateDay_errorAndWarnings_hasErrorsSortedByItemThenRule() {
        ValidationResult result = service.validateDay(List.of(
                item(1, "08:00", 400),
                item(2, "14:00", 400, BASE_LAT + 0.1079, BASE_LNG),
                item(3, null, 30)));

        assertThat(result.status()).isEqualTo(ValidationStatus.HAS_ERRORS);
        assertThat(result.issues()).extracting(ValidationIssue::itemOrder, ValidationIssue::ruleCode)
                .containsExactly(
                        tuple(2, RuleCode.TIME_OVERLAP),
                        tuple(2, RuleCode.TRAVEL_TOO_SHORT),
                        tuple(3, RuleCode.TIME_MISSING),
                        tuple(null, RuleCode.DAY_TOO_LONG));
    }
}
