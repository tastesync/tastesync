package com.ssafy.tastesync.common;

import org.springframework.http.HttpStatus;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 응답 코드. 새 코드는 설계 산출물 3.4절에 먼저 추가한 뒤 여기에 넣는다.
 * HTTP 상태는 기능 명세서 "에러 코드" 표를 따른다.
 */
@Getter
@RequiredArgsConstructor
public enum ResCode {

    // 성공
    S000(HttpStatus.OK, "성공"),

    // 공통
    C001(HttpStatus.BAD_REQUEST, "요청 값이 올바르지 않습니다."),
    C002(HttpStatus.NOT_FOUND, "없는 API입니다."),
    C999(HttpStatus.INTERNAL_SERVER_ERROR, "서버 내부 오류가 발생했습니다."),

    // 인증·권한
    A001(HttpStatus.UNAUTHORIZED, "로그인이 필요합니다."),
    A002(HttpStatus.UNAUTHORIZED, "토큰이 만료되었습니다."),
    A003(HttpStatus.UNAUTHORIZED, "토큰이 유효하지 않습니다."),
    A004(HttpStatus.FORBIDDEN, "권한이 없습니다."),
    A005(HttpStatus.UNAUTHORIZED, "이메일 또는 비밀번호가 일치하지 않습니다."),

    // 회원
    M001(HttpStatus.CONFLICT, "이미 사용 중인 이메일입니다."),
    M002(HttpStatus.NOT_FOUND, "회원이 없습니다."),
    M003(HttpStatus.BAD_REQUEST, "현재 비밀번호가 일치하지 않습니다."),
    M004(HttpStatus.CONFLICT, "방장인 여행이 있어 탈퇴할 수 없습니다."),

    // 파일
    F001(HttpStatus.INTERNAL_SERVER_ERROR, "사진을 저장하지 못했습니다."),
    F002(HttpStatus.BAD_REQUEST, "JPEG·PNG 사진만, 5MB까지 올릴 수 있습니다."),

    // 게시판
    P001(HttpStatus.NOT_FOUND, "게시글이 없거나 삭제되었습니다."),

    // 여행·일정
    T001(HttpStatus.NOT_FOUND, "여행이 없습니다."),
    T002(HttpStatus.NOT_FOUND, "일차가 없거나 이 여행에 속하지 않습니다."),
    T003(HttpStatus.NOT_FOUND, "일정 항목이 없거나 이 여행에 속하지 않습니다."),
    T004(HttpStatus.BAD_REQUEST, "시작일이 종료일보다 늦습니다."),
    T005(HttpStatus.BAD_REQUEST, "순서 변경 목록이 실제 항목과 다릅니다."),
    T006(HttpStatus.BAD_REQUEST, "초대 코드가 없거나 만료되었습니다."),
    T007(HttpStatus.CONFLICT, "다른 참여자가 먼저 일정을 수정했습니다."),
    T008(HttpStatus.CONFLICT, "참여 인원 상한을 넘었습니다."),

    // 관광지·지역
    G001(HttpStatus.NOT_FOUND, "관광지가 없습니다."),
    G002(HttpStatus.BAD_REQUEST, "존재하지 않는 지역 코드입니다."),
    G003(HttpStatus.BAD_GATEWAY, "관광공사 API 오류가 발생했습니다."),
    G004(HttpStatus.CONFLICT, "같은 시도의 관광지 동기화가 실행 중입니다."),

    // AI·검진
    I001(HttpStatus.BAD_GATEWAY, "AI 서비스 오류가 발생했습니다."),
    I002(HttpStatus.BAD_GATEWAY, "AI 응답을 해석하지 못했습니다."),
    I003(HttpStatus.GATEWAY_TIMEOUT, "AI 응답 시간이 초과되었습니다."),
    I004(HttpStatus.UNPROCESSABLE_CONTENT, "검진 오류가 있어 대안을 적용할 수 없습니다."),
    I005(HttpStatus.TOO_MANY_REQUESTS, "오늘 AI 호출 한도를 넘었습니다."),
    I006(HttpStatus.UNPROCESSABLE_CONTENT, "추천할 후보 장소가 부족합니다.");

    private final HttpStatus httpStatus;
    private final String msg;

    public String getCode() {
        return name();
    }
}
