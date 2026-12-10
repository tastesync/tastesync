package com.ssafy.tastesync.common;

import lombok.Getter;

/**
 * 업무 실패는 모두 이 예외로 던진다. (컨벤션 7절)
 * <pre>throw new BusinessException(ResCode.T007);</pre>
 * 추가 정보가 필요하면 detail 에 담는다. 응답의 data.body 로 나간다.
 */
@Getter
public class BusinessException extends RuntimeException {

    private final ResCode resCode;
    private final Object detail;

    public BusinessException(ResCode resCode) {
        this(resCode, null);
    }

    public BusinessException(ResCode resCode, Object detail) {
        super(resCode.getMsg());
        this.resCode = resCode;
        this.detail = detail;
    }
}
