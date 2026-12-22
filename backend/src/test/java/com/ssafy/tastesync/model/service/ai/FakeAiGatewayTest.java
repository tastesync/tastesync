package com.ssafy.tastesync.model.service.ai;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import com.ssafy.tastesync.model.dto.enums.InterestTag;
import com.ssafy.tastesync.model.service.ai.dto.AiItem;
import com.ssafy.tastesync.model.service.ai.dto.AiOption;
import com.ssafy.tastesync.model.service.ai.dto.AiPlanInput;
import com.ssafy.tastesync.model.service.ai.dto.AiPlanResult;
import com.ssafy.tastesync.model.service.ai.dto.Candidate;
import com.ssafy.tastesync.model.service.ai.dto.Region;

class FakeAiGatewayTest {

    private final FakeAiGateway gateway = new FakeAiGateway();

    @Test
    void generate_twoOptionsFromInputCandidates() {
        List<Candidate> candidates = AiTestData.candidates(30);
        Set<Long> candidateNos = candidates.stream().map(Candidate::attractionNo).collect(Collectors.toSet());

        AiPlanResult result = gateway.generate(AiTestData.input(30));

        assertThat(result.options()).hasSize(2);
        for (AiOption option : result.options()) {
            assertThat(option.items()).hasSizeBetween(4, 6);
            List<Long> nos = option.items().stream().map(AiItem::attractionNo).toList();
            assertThat(candidateNos).containsAll(nos);
            assertThat(nos).doesNotHaveDuplicates();
            assertThat(option.items()).allSatisfy(item -> assertThat(item.visitTime()).matches("\\d{2}:\\d{2}"));
        }
    }

    @Test
    void generate_firstOption_picksNearestNext() {
        List<Candidate> candidates = List.of(at(101, "33.5000"), at(102, "33.2500"), at(103, "33.5010"),
                at(104, "33.2400"), at(105, "33.5020"), at(106, "33.5030"));

        AiPlanResult result = gateway.generate(new AiPlanInput(candidates, List.of()));

        assertThat(result.options().getFirst().items().stream().map(AiItem::attractionNo).toList())
                .startsWith(101L, 103L, 105L, 106L);
    }

    private static Candidate at(long no, String latitude) {
        return new Candidate(no, "장소" + no, List.of(InterestTag.SEA), 60, 5000,
                new BigDecimal(latitude), new BigDecimal("126.5000"));
    }

    @Test
    void generate_regions_eachOptionFromItsRegion() {
        List<Candidate> candidates = new ArrayList<>();
        for (long no = 101; no <= 112; no++) {
            candidates.add(at(no, "33.5000").withRegion(no <= 106 ? "A" : "B"));
        }
        AiPlanInput input = new AiPlanInput(candidates, List.of(), List.of(new Region("A", 6), new Region("B", 6)));

        AiPlanResult result = gateway.generate(input);

        assertThat(result.options().get(0).items()).extracting(AiItem::attractionNo).allMatch(no -> no <= 106);
        assertThat(result.options().get(1).items()).extracting(AiItem::attractionNo).allMatch(no -> no > 106);
    }

    @Test
    void generate_minimumFiveCandidates_noDuplicateInOption() {
        AiPlanResult result = gateway.generate(AiTestData.input(5));

        assertThat(result.options()).allSatisfy(option ->
                assertThat(option.items().stream().map(AiItem::attractionNo).toList()).doesNotHaveDuplicates());
    }
}
