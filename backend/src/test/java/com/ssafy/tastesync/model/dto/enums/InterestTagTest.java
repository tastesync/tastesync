package com.ssafy.tastesync.model.dto.enums;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class InterestTagTest {

    @Test
    void values_nineTagsInDesignOrder() {
        assertThat(InterestTag.values()).extracting(Enum::name).containsExactly(
                "NATURE", "SEA", "HISTORY", "CULTURE_ART", "RESTAURANT", "CAFE", "SHOPPING", "LEPORTS", "NIGHT_VIEW");
        assertThat(InterestTag.values()).extracting(InterestTag::getLabel).containsExactly(
                "자연", "바다", "역사·전통", "문화·예술", "맛집", "카페", "쇼핑", "체험·레포츠", "야경");
    }

    @Test
    void fromCsv_pilotDataFormat_keepsOrder() {
        assertThat(InterestTag.fromCsv("SEA,NIGHT_VIEW")).containsExactly(InterestTag.SEA, InterestTag.NIGHT_VIEW);
        assertThat(InterestTag.fromCsv("CULTURE_ART, LEPORTS ,NATURE"))
                .containsExactly(InterestTag.CULTURE_ART, InterestTag.LEPORTS, InterestTag.NATURE);
    }

    @Test
    void fromCsv_emptyOrUnknown_skips() {
        assertThat(InterestTag.fromCsv(null)).isEmpty();
        assertThat(InterestTag.fromCsv("")).isEmpty();
        assertThat(InterestTag.fromCsv("UNKNOWN,RESTAURANT,sea")).containsExactly(InterestTag.RESTAURANT);
    }
}
