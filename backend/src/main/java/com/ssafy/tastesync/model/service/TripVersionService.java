package com.ssafy.tastesync.model.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.ssafy.tastesync.common.BusinessException;
import com.ssafy.tastesync.common.ResCode;
import com.ssafy.tastesync.model.dao.TripDao;

import lombok.RequiredArgsConstructor;

/**
 * 여행 version 을 바꾸는 유일한 클래스. (F12, A 제공, B 의 방장 확정도 사용)
 * 일정이 바뀌는 요청(항목 추가·수정·삭제·순서 변경, 여행 정보 수정·삭제, AI 대안 적용)만 부른다.
 * 참여와 관심 분야 저장은 부르지 않는다.
 */
@Service
@RequiredArgsConstructor
public class TripVersionService {

    private final TripDao tripDao;

    /**
     * version 이 expectedVersion 과 같을 때만 1 올리고 새 version 을 돌려준다.
     * 일정을 바꾸기 전에 먼저 부른다. 실패하면 호출한 쪽 트랜잭션 전체가 취소된다.
     * <p>
     * 호출한 쪽의 트랜잭션 안에서만 부를 수 있다(MANDATORY). 트랜잭션 밖에서 부르면 바로 예외가 난다.
     * 권한 검사(TripAccessService)를 먼저 해서 여행이 있는 것이 확인된 뒤에 부른다.
     *
     * @throws BusinessException 다른 요청이 먼저 version 을 바꿨으면 T007
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public long advance(Long tripId, Long expectedVersion) {
        if (tripDao.updateVersion(tripId, expectedVersion) == 0) {
            throw new BusinessException(ResCode.T007);
        }
        return expectedVersion + 1;
    }
}
