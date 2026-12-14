package com.ssafy.tastesync.model.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.ssafy.tastesync.common.BusinessException;
import com.ssafy.tastesync.common.ResCode;
import com.ssafy.tastesync.model.dao.RegionDao;
import com.ssafy.tastesync.model.dto.ContentType;
import com.ssafy.tastesync.model.dto.Gugun;
import com.ssafy.tastesync.model.dto.response.ContentTypeResponse;
import com.ssafy.tastesync.model.dto.response.GugunResponse;

@ExtendWith(MockitoExtension.class)
class BasicRegionServiceTest {

    @Mock
    private RegionDao regionDao;

    @InjectMocks
    private BasicRegionService regionService;

    @Test
    void getGuguns_returnsCodeAndName() {
        Gugun gugun = new Gugun();
        gugun.setSidoCode(39);
        gugun.setGugunCode(4);
        gugun.setGugunName("제주시");
        given(regionDao.existsSido(39)).willReturn(true);
        given(regionDao.findGuguns(39)).willReturn(List.of(gugun));

        assertThat(regionService.getGuguns(39)).containsExactly(new GugunResponse(4, "제주시"));
    }

    @Test
    void getGuguns_unknownSido_throwsG002() {
        given(regionDao.existsSido(99)).willReturn(false);

        assertThatThrownBy(() -> regionService.getGuguns(99)).isInstanceOf(BusinessException.class)
                .extracting("resCode").isEqualTo(ResCode.G002);
        verify(regionDao, never()).findGuguns(99);
    }

    @Test
    void getContentTypes_fromRegionDao() {
        ContentType type = new ContentType();
        type.setContentTypeId(39);
        type.setContentTypeName("음식점");
        given(regionDao.findContentTypes()).willReturn(List.of(type));

        assertThat(regionService.getContentTypes()).containsExactly(new ContentTypeResponse(39, "음식점"));
    }
}
