package com.ssafy.tastesync.restcontroller;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.ssafy.tastesync.common.ApiResponse;
import com.ssafy.tastesync.common.PageResponse;
import com.ssafy.tastesync.model.dto.request.PostCreateRequest;
import com.ssafy.tastesync.model.dto.request.PostSearchRequest;
import com.ssafy.tastesync.model.dto.request.PostUpdateRequest;
import com.ssafy.tastesync.model.dto.response.PostDetailResponse;
import com.ssafy.tastesync.model.dto.response.PostSummaryResponse;
import com.ssafy.tastesync.model.service.PostService;
import com.ssafy.tastesync.security.LoginMember;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 * 작성·수정은 multipart 폼으로 받는다. 글자 값과 사진(image)을 함께 @ModelAttribute 로 묶는다.
 */
@Tag(name = "F13 게시판")
@RestController
@RequestMapping("/api/posts")
@RequiredArgsConstructor
public class PostController {

    private final PostService postService;

    @Operation(summary = "게시글 목록", description = "로그인 없이. 최신순, 제목 검색. page 는 1부터, size 는 최대 50")
    @GetMapping
    public ApiResponse<PageResponse<PostSummaryResponse>> getPosts(
            @Valid @ParameterObject PostSearchRequest request) {
        return ApiResponse.success(postService.getPosts(request));
    }

    @Operation(summary = "게시글 상세", description = "로그인 없이. 첨부 여행은 저장해 둔 스냅샷. 없거나 삭제된 글 P001")
    @GetMapping("/{postId}")
    public ApiResponse<PostDetailResponse> getDetail(@PathVariable Long postId) {
        return ApiResponse.success(postService.getDetail(postId));
    }

    @Operation(summary = "게시글 작성", description = "사진 1장과 여행 첨부는 선택. 방장이 아닌 여행 A004, 없는 여행 T001, "
            + "JPEG·PNG 가 아니거나 5MB 를 넘으면 F002")
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<PostDetailResponse> create(@AuthenticationPrincipal LoginMember loginMember,
                                                  @Valid @ModelAttribute PostCreateRequest request) {
        return ApiResponse.success(postService.create(loginMember.mno(), request));
    }

    @Operation(summary = "게시글 수정", description = "작성자만(A004). 사진(imageAction)과 첨부 여행(tripAction)은 각각 "
            + "KEEP·REPLACE·CLEAR, 없으면 KEEP. REPLACE 인데 image 나 tripId 가 없으면 C001")
    @PutMapping(value = "/{postId}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<PostDetailResponse> update(@AuthenticationPrincipal LoginMember loginMember,
                                                  @PathVariable Long postId,
                                                  @Valid @ModelAttribute PostUpdateRequest request) {
        return ApiResponse.success(postService.update(loginMember.mno(), postId, request));
    }

    /** 화면 api/post.js 와 이름을 맞추려고 deletePost 로 짓는다. (JS 에서 delete 는 함수 이름으로 못 쓴다) */
    @Operation(summary = "게시글 삭제", description = "작성자만(A004). 사진 파일도 지운다. 없거나 이미 삭제된 글 P001")
    @DeleteMapping("/{postId}")
    public ApiResponse<Void> deletePost(@AuthenticationPrincipal LoginMember loginMember, @PathVariable Long postId) {
        postService.delete(loginMember.mno(), postId);
        return ApiResponse.success();
    }
}
