package com.ssafy.tastesync.common;

/**
 * 모든 API 의 응답 본문.
 * <pre>
 * { "result": "success", "resCode": "S000", "data": { "msg": "성공", "body": { ... } } }
 * { "result": "fail",    "resCode": "T007", "data": { "msg": "다른 참여자가 ...", "body": null } }
 * </pre>
 * 성공은 HTTP 200, 실패는 ResCode 의 HTTP 상태로 보낸다.
 */
public record ApiResponse<T>(String result, String resCode, Data<T> data) {

    public record Data<T>(String msg, T body) {
    }

    public static <T> ApiResponse<T> success(T body) {
        return new ApiResponse<>("success", ResCode.S000.getCode(), new Data<>(ResCode.S000.getMsg(), body));
    }

    public static ApiResponse<Void> success() {
        return success(null);
    }

    public static ApiResponse<Object> fail(ResCode resCode) {
        return fail(resCode, null);
    }

    public static ApiResponse<Object> fail(ResCode resCode, Object detail) {
        return new ApiResponse<>("fail", resCode.getCode(), new Data<>(resCode.getMsg(), detail));
    }
}
