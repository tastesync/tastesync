package com.ssafy.tastesync.model.service.ai;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import com.ssafy.tastesync.model.dto.enums.InterestTag;
import com.ssafy.tastesync.model.service.ai.dto.AiPlanInput;
import com.ssafy.tastesync.model.service.ai.dto.AnonymousPreference;
import com.ssafy.tastesync.model.service.ai.dto.Candidate;
import com.ssafy.tastesync.model.service.ai.dto.CandidateSet;
import com.ssafy.tastesync.model.service.ai.dto.Region;

class RegionLabelerTest {

    private static final List<AnonymousPreference> PREFERENCES =
            List.of(new AnonymousPreference(List.of(InterestTag.SEA)));

    @Test
    void input_fourClusters_namedWestToEastWithNearest() {
        // 제주 서부·제주시·남부(서귀포)·동부 근처에 3곳씩
        List<Candidate> candidates = new ArrayList<>();
        addCluster(candidates, 100, 33.39, 126.24); // 서부
        addCluster(candidates, 200, 33.50, 126.53); // 제주시
        addCluster(candidates, 300, 33.25, 126.56); // 남부
        addCluster(candidates, 400, 33.46, 126.93); // 동부

        AiPlanInput input = RegionLabeler.input(new CandidateSet(candidates, PREFERENCES));

        Map<Long, String> regionByNo = input.candidates().stream()
                .collect(Collectors.toMap(Candidate::attractionNo, Candidate::region));
        assertThat(regionByNo.get(100L)).isEqualTo("R1");
        assertThat(regionByNo.get(400L)).isEqualTo("R4");
        // 같은 무리는 같은 권역, 다른 무리는 다른 권역
        for (long base : List.of(100L, 200L, 300L, 400L)) {
            assertThat(regionByNo.get(base + 1)).isEqualTo(regionByNo.get(base));
            assertThat(regionByNo.get(base + 2)).isEqualTo(regionByNo.get(base));
        }
        assertThat(regionByNo.values()).containsOnly("R1", "R2", "R3", "R4");
        assertThat(input.regions()).extracting(Region::name).containsExactly("R1", "R2", "R3", "R4");
        assertThat(input.regions()).extracting(Region::count).containsOnly(3);
        assertThat(input.regions()).allSatisfy(region -> assertThat(region.nearest()).isNotNull().isNotEqualTo(region.name()));
        assertThat(input.preferences()).isEqualTo(PREFERENCES);
    }

    @Test
    void input_keepsOrderAndOtherFields() {
        List<Candidate> candidates = new ArrayList<>();
        addCluster(candidates, 100, 33.39, 126.24);
        addCluster(candidates, 200, 33.46, 126.93);

        AiPlanInput input = RegionLabeler.input(new CandidateSet(candidates, PREFERENCES));

        assertThat(input.candidates()).extracting(Candidate::attractionNo)
                .containsExactlyElementsOf(candidates.stream().map(Candidate::attractionNo).toList());
        assertThat(input.candidates().getFirst()).isEqualTo(candidates.getFirst().withRegion(input.candidates().getFirst().region()));
    }

    @Test
    void input_fewerThanFourPlaces_onePerPlace() {
        List<Candidate> candidates = List.of(candidate(1, 33.39, 126.24), candidate(2, 33.46, 126.93));

        AiPlanInput input = RegionLabeler.input(new CandidateSet(candidates, PREFERENCES));

        assertThat(input.candidates()).extracting(Candidate::region).containsExactly("R1", "R2");
        assertThat(input.regions()).containsExactly(new Region("R1", "R2", 1), new Region("R2", "R1", 1));
    }

    @Test
    void input_samePlaceRepeated_noEmptyRegion() {
        List<Candidate> candidates = List.of(candidate(1, 33.5, 126.5), candidate(2, 33.5, 126.5),
                candidate(3, 33.5, 126.5), candidate(4, 33.5, 126.5), candidate(5, 33.5, 126.5));

        AiPlanInput input = RegionLabeler.input(new CandidateSet(candidates, PREFERENCES));

        assertThat(input.regions()).allSatisfy(region -> assertThat(region.count()).isPositive());
        assertThat(input.regions().stream().mapToInt(Region::count).sum()).isEqualTo(5);
    }

    @Test
    void input_noCoordinates_noRegion() {
        List<Candidate> candidates = List.of(new Candidate(1L, "장소1", List.of(InterestTag.SEA), 60, 0, null, null));

        AiPlanInput input = RegionLabeler.input(new CandidateSet(candidates, PREFERENCES));

        assertThat(input.candidates().getFirst().region()).isNull();
        assertThat(input.regions()).isEmpty();
    }

    private static void addCluster(List<Candidate> list, int base, double latitude, double longitude) {
        list.add(candidate(base, latitude, longitude));
        list.add(candidate(base + 1, latitude + 0.01, longitude + 0.01));
        list.add(candidate(base + 2, latitude - 0.01, longitude + 0.02));
    }

    private static Candidate candidate(long no, double latitude, double longitude) {
        return new Candidate(no, "장소" + no, List.of(InterestTag.SEA), 60, 0,
                BigDecimal.valueOf(latitude), BigDecimal.valueOf(longitude));
    }
}
