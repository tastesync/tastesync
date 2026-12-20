package com.ssafy.tastesync.model.service;

import com.ssafy.tastesync.model.dto.request.MemberUpdateRequest;
import com.ssafy.tastesync.model.dto.request.MemberWithdrawRequest;
import com.ssafy.tastesync.model.dto.request.PasswordChangeRequest;
import com.ssafy.tastesync.model.dto.request.SignupRequest;
import com.ssafy.tastesync.model.dto.response.EmailCheckResponse;
import com.ssafy.tastesync.model.dto.response.MemberResponse;

public interface MemberService {

    /** @throws com.ssafy.tastesync.common.BusinessException 이미 쓰는 이메일이면 M001 */
    MemberResponse create(SignupRequest request);

    EmailCheckResponse isEmailAvailable(String email);

    /** @throws com.ssafy.tastesync.common.BusinessException 회원이 없으면 M002 */
    MemberResponse getMe(Long mno);

    /** 이름을 바꾸고 바뀐 정보를 돌려준다. @throws com.ssafy.tastesync.common.BusinessException 회원이 없으면 M002 */
    MemberResponse updateMe(Long mno, MemberUpdateRequest request);

    /**
     * 현재 비밀번호를 확인하고 새 비밀번호로 바꾼다. 이미 발급한 토큰은 그대로 둔다.
     * @throws com.ssafy.tastesync.common.BusinessException 회원이 없으면 M002, 현재 비밀번호가 틀리면 M003
     */
    void changePassword(Long mno, PasswordChangeRequest request);

    /**
     * 탈퇴. 참여 정보, 글과 사진, 회원을 실제로 지운다. 참여했던 여행의 일정은 남는다.
     * @throws com.ssafy.tastesync.common.BusinessException 회원이 없으면 M002, 관리자면 A004,
     *         비밀번호가 틀리면 M003, 방장인 여행이 있으면 M004
     */
    void withdraw(Long mno, MemberWithdrawRequest request);
}
