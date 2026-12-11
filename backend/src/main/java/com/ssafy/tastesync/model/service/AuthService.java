package com.ssafy.tastesync.model.service;

import com.ssafy.tastesync.model.dto.request.LoginRequest;
import com.ssafy.tastesync.model.dto.response.LoginResponse;

public interface AuthService {

    /** @throws com.ssafy.tastesync.common.BusinessException 회원이 없거나 비밀번호가 틀리면 A005 */
    LoginResponse login(LoginRequest request);
}
