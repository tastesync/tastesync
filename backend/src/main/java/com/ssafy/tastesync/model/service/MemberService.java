package com.ssafy.tastesync.model.service;

import com.ssafy.tastesync.model.dto.request.SignupRequest;
import com.ssafy.tastesync.model.dto.response.EmailCheckResponse;
import com.ssafy.tastesync.model.dto.response.MemberResponse;

public interface MemberService {

    /** @throws com.ssafy.tastesync.common.BusinessException 이미 쓰는 이메일이면 M001 */
    MemberResponse create(SignupRequest request);

    EmailCheckResponse isEmailAvailable(String email);

    /** @throws com.ssafy.tastesync.common.BusinessException 회원이 없으면 M002 */
    MemberResponse getMe(Long mno);
}
