package com.ssafy.tastesync.model.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.ssafy.tastesync.common.BusinessException;
import com.ssafy.tastesync.common.ResCode;
import com.ssafy.tastesync.config.TripPolicyProperties;
import com.ssafy.tastesync.model.dao.TripDao;
import com.ssafy.tastesync.model.dao.TripInviteDao;
import com.ssafy.tastesync.model.dao.TripMemberDao;
import com.ssafy.tastesync.model.dto.TripInvite;
import com.ssafy.tastesync.model.dto.TripMember;
import com.ssafy.tastesync.model.dto.enums.TripRole;
import com.ssafy.tastesync.model.dto.response.InviteResponse;
import com.ssafy.tastesync.model.dto.response.TripJoinResponse;

import lombok.RequiredArgsConstructor;

/**
 * F06 초대·참여. 현재 시각은 Clock(KST)에서 읽어 만료를 Java 에서 판단한다.
 */
@Service
@RequiredArgsConstructor
public class BasicInviteService implements InviteService {

    /** 코드가 우연히 겹치면 다시 만든다. 36^8 개 중에서 고르므로 사실상 한 번에 끝난다. */
    static final int MAX_CODE_ATTEMPTS = 3;

    private final TripInviteDao tripInviteDao;
    private final TripDao tripDao;
    private final TripMemberDao tripMemberDao;
    private final TripAccessService tripAccessService;
    private final InviteCodeGenerator inviteCodeGenerator;
    private final TripPolicyProperties tripPolicy;
    private final Clock clock;

    @Override
    @Transactional
    public InviteResponse issue(Long mno, Long tripId) {
        tripAccessService.requireOwner(tripId, mno);

        LocalDateTime now = now();
        tripInviteDao.expireActive(tripId, now);
        LocalDateTime expiresAt = now.plusHours(tripPolicy.inviteTtlHours());

        DuplicateKeyException lastError = null;
        for (int attempt = 0; attempt < MAX_CODE_ATTEMPTS; attempt++) {
            TripInvite invite = TripInvite.of(tripId, inviteCodeGenerator.generate(), expiresAt, mno);
            try {
                tripInviteDao.insert(invite);
                return InviteResponse.of(invite, now);
            } catch (DuplicateKeyException e) {
                lastError = e;
            }
        }
        throw lastError;
    }

    /**
     * 노션 F06 의 처리 순서(코드 확인 → 이미 참여 → 잠금 후 인원 → 등록)와 결과는 같다.
     * 다만 같은 회원이 동시에 두 번 보내도 한 번만 들어가도록 "이미 참여" 확인을 잠금 뒤에 한다.
     * READ_COMMITTED: MySQL 기본(REPEATABLE READ)이면 잠금을 기다린 뒤에도 코드를 읽은 시점의 참여자를 보게 되어
     * 동시에 들어온 사람이 정원을 넘길 수 있다.
     */
    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public TripJoinResponse join(Long mno, String rawCode) {
        TripInvite invite = findUsableInvite(rawCode);
        Long tripId = invite.getTripId();

        if (tripDao.lockById(tripId) == null) {
            throw new BusinessException(ResCode.T006);
        }
        TripMember existing = tripMemberDao.findByTripIdAndMno(tripId, mno);
        if (existing != null) {
            return TripJoinResponse.of(existing, true);
        }
        if (tripMemberDao.countByTripId(tripId) >= tripPolicy.maxMembers()) {
            throw new BusinessException(ResCode.T008);
        }
        tripMemberDao.insert(TripMember.of(tripId, mno, TripRole.MEMBER));
        return TripJoinResponse.of(tripMemberDao.findByTripIdAndMno(tripId, mno), false);
    }

    /** 공백·소문자를 정리하고 찾는다. 형식이 틀리거나, 없거나, 만료됐으면 모두 T006. */
    private TripInvite findUsableInvite(String rawCode) {
        String code = rawCode.trim().toUpperCase(Locale.ROOT);
        if (!isWellFormed(code)) {
            throw new BusinessException(ResCode.T006);
        }
        TripInvite invite = tripInviteDao.findByCode(code);
        if (invite == null || invite.isExpiredAt(now())) {
            throw new BusinessException(ResCode.T006);
        }
        return invite;
    }

    /**
     * 현재 시각(KST)을 초 단위로 자른다. DB 의 DATETIME 은 초 아래를 반올림해 저장하므로,
     * 자르지 않으면 "지금 만료"로 저장한 코드가 최대 1초 동안 더 쓰일 수 있다.
     */
    private LocalDateTime now() {
        return LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
    }

    private boolean isWellFormed(String code) {
        if (code.length() != tripPolicy.inviteCodeLength()) {
            return false;
        }
        return code.chars().allMatch(ch -> InviteCodeGenerator.ALPHABET.indexOf(ch) >= 0);
    }
}
