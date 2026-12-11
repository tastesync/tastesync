package com.ssafy.tastesync.model.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ssafy.tastesync.common.BusinessException;
import com.ssafy.tastesync.common.ResCode;
import com.ssafy.tastesync.model.dao.TripDao;
import com.ssafy.tastesync.model.dao.TripDayDao;
import com.ssafy.tastesync.model.dao.TripMemberDao;
import com.ssafy.tastesync.model.dto.TripDay;
import com.ssafy.tastesync.model.dto.TripMember;

import lombok.RequiredArgsConstructor;

/**
 * 여행 권한과 소속 검사. 여행 관련 서비스는 모두 이 클래스로 먼저 검사한다. (A 제공, B 도 사용)
 * 권한은 trip_members 로만 판단한다. trips.mno 는 만든 사람 기록일 뿐이다.
 * 시그니처를 바꾸기 전에 B 에게 먼저 알린다. (컨벤션 1절)
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TripAccessService {

    private final TripDao tripDao;
    private final TripMemberDao tripMemberDao;
    private final TripDayDao tripDayDao;

    /**
     * 참여자인지 검사하고 참여 정보를 돌려준다.
     * @throws BusinessException 여행이 없으면 T001, 참여자가 아니면 A004
     */
    public TripMember requireMember(Long tripId, Long mno) {
        TripMember member = tripMemberDao.findByTripIdAndMno(tripId, mno);
        if (member != null) {
            return member;
        }
        // 참여 정보가 없을 때만 여행이 있는지 한 번 더 본다. (대부분의 요청은 위에서 끝난다)
        throw new BusinessException(tripDao.existsById(tripId) ? ResCode.A004 : ResCode.T001);
    }

    /**
     * 방장인지 검사하고 참여 정보를 돌려준다.
     * @throws BusinessException 여행이 없으면 T001, 방장이 아니면 A004
     */
    public TripMember requireOwner(Long tripId, Long mno) {
        TripMember member = requireMember(tripId, mno);
        if (!member.isOwner()) {
            throw new BusinessException(ResCode.A004);
        }
        return member;
    }

    /**
     * 일차가 이 여행에 속하는지 검사하고 일차를 돌려준다. 참여 여부는 검사하지 않으므로 requireMember 다음에 부른다.
     * @throws BusinessException 일차가 없거나 다른 여행의 일차면 T002
     */
    public TripDay requireDay(Long tripId, Long dayId) {
        TripDay day = tripDayDao.findById(dayId);
        if (day == null || !day.getTripId().equals(tripId)) {
            throw new BusinessException(ResCode.T002);
        }
        return day;
    }
}
