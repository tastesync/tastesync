package com.ssafy.tastesync.model.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willAnswer;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.ssafy.tastesync.common.BusinessException;
import com.ssafy.tastesync.common.PageResponse;
import com.ssafy.tastesync.common.ResCode;
import com.ssafy.tastesync.model.dao.PostDao;
import com.ssafy.tastesync.model.dto.Post;
import com.ssafy.tastesync.model.dto.PostDetailRow;
import com.ssafy.tastesync.model.dto.enums.EditAction;
import com.ssafy.tastesync.model.dto.request.PostCreateRequest;
import com.ssafy.tastesync.model.dto.request.PostSearchRequest;
import com.ssafy.tastesync.model.dto.request.PostUpdateRequest;
import com.ssafy.tastesync.model.dto.response.PostSummaryResponse;
import com.ssafy.tastesync.model.dto.response.TripSnapshot;
import com.ssafy.tastesync.model.service.file.FileStorage;

import tools.jackson.databind.json.JsonMapper;

@ExtendWith(MockitoExtension.class)
class BasicPostServiceTest {

    private static final Long AUTHOR = 1L;
    private static final Long OTHER = 2L;
    private static final Long POST_ID = 5L;
    private static final Long TRIP_ID = 10L;
    private static final String OLD_PATH = "posts/old.jpg";
    private static final String NEW_PATH = "posts/new.jpg";
    private static final String OLD_SNAPSHOT = "{\"title\":\"예전 일정\"}";
    private static final LocalDate START = LocalDate.of(2026, 12, 24);
    private static final MockMultipartFile IMAGE = new MockMultipartFile("image", new byte[] {1});
    private static final MockMultipartFile EMPTY_IMAGE = new MockMultipartFile("image", new byte[0]);

    @Mock
    private PostDao postDao;
    @Mock
    private TripAccessService tripAccessService;
    @Mock
    private TripSnapshotAssembler tripSnapshotAssembler;
    @Mock
    private FileStorage fileStorage;

    private BasicPostService postService;

    @BeforeEach
    void setUp() {
        postService = new BasicPostService(postDao, tripAccessService, tripSnapshotAssembler, fileStorage,
                JsonMapper.builder().build());
        // 실제 트랜잭션 대신 완료 콜백만 모은다. complete(...) 로 커밋과 롤백을 흉내 낸다.
        TransactionSynchronizationManager.initSynchronization();
    }

    @AfterEach
    void tearDown() {
        TransactionSynchronizationManager.clearSynchronization();
    }

    // ---------- 목록·상세 ----------

    @Test
    void getPosts_noCondition_usesDefaults() {
        PageResponse<PostSummaryResponse> page = postService.getPosts(new PostSearchRequest("  ", null, null));

        assertThat(page.page()).isEqualTo(1);
        assertThat(page.size()).isEqualTo(10);
        verify(postDao).findPage(null, 10, 0);
    }

    @Test
    void getPosts_trimsKeywordAndLimitsSize() {
        postService.getPosts(new PostSearchRequest(" 제주 ", 3, 999));

        verify(postDao).findPage("제주", 50, 100);
        verify(postDao).count("제주");
    }

    @Test
    void getPosts_tooLargePage_throwsC001() {
        assertCode(() -> postService.getPosts(new PostSearchRequest(null, Integer.MAX_VALUE, 50)), ResCode.C001);
    }

    @Test
    void getDetail_missingOrDeleted_throwsP001() {
        assertCode(() -> postService.getDetail(POST_ID), ResCode.P001);
    }

    // ---------- 작성 ----------

    @Test
    void create_textOnly_savesWithoutImageAndTrip() {
        givenInsertAndDetail();

        postService.create(AUTHOR, new PostCreateRequest(" 제목 ", "본문", null, EMPTY_IMAGE));

        Post saved = insertedPost();
        assertThat(saved.getMno()).isEqualTo(AUTHOR);
        assertThat(saved.getTitle()).isEqualTo("제목");
        assertThat(saved.getImagePath()).isNull();
        assertThat(saved.getTripSnapshot()).isNull();
        verifyNoInteractions(fileStorage, tripAccessService);
    }

    @Test
    void create_withTripAndImage_savesBoth_commitKeepsNewFile() {
        givenInsertAndDetail();
        given(tripSnapshotAssembler.assemble(TRIP_ID)).willReturn(snapshot());
        given(fileStorage.store(IMAGE)).willReturn(NEW_PATH);

        postService.create(AUTHOR, new PostCreateRequest("제목", "본문", TRIP_ID, IMAGE));
        complete(TransactionSynchronization.STATUS_COMMITTED);

        Post saved = insertedPost();
        assertThat(saved.getImagePath()).isEqualTo(NEW_PATH);
        assertThat(saved.getTripSnapshot()).contains("지금 일정");
        verify(tripAccessService).requireOwner(TRIP_ID, AUTHOR);
        verify(fileStorage, never()).delete(NEW_PATH);
    }

    @Test
    void create_tripOfAnotherOwner_throwsA004WithoutStoringImage() {
        given(tripAccessService.requireOwner(TRIP_ID, AUTHOR)).willThrow(new BusinessException(ResCode.A004));

        assertCode(() -> postService.create(AUTHOR, new PostCreateRequest("제목", "본문", TRIP_ID, IMAGE)),
                ResCode.A004);
        verifyNoInteractions(fileStorage, postDao);
    }

    @Test
    void create_insertFails_rollbackDeletesNewFile() {
        given(fileStorage.store(IMAGE)).willReturn(NEW_PATH);
        willThrow(new IllegalStateException("DB 오류")).given(postDao).insert(any());

        assertThatThrownBy(() -> postService.create(AUTHOR, new PostCreateRequest("제목", "본문", null, IMAGE)))
                .isInstanceOf(IllegalStateException.class);
        complete(TransactionSynchronization.STATUS_ROLLED_BACK);

        verify(fileStorage).delete(NEW_PATH);
    }

    // ---------- 수정 ----------

    @Test
    void update_noActions_keepsImageAndSnapshot() {
        Post post = givenPost();

        // KEEP 이면 같이 온 여행과 사진은 쓰지 않는다.
        postService.update(AUTHOR, POST_ID, new PostUpdateRequest("새 제목", "새 본문", null, TRIP_ID, null, IMAGE));

        assertThat(post.getTitle()).isEqualTo("새 제목");
        assertThat(post.getContent()).isEqualTo("새 본문");
        assertThat(post.getImagePath()).isEqualTo(OLD_PATH);
        assertThat(post.getTripSnapshot()).isEqualTo(OLD_SNAPSHOT);
        verify(postDao).update(post);
        verifyNoInteractions(fileStorage, tripAccessService);
    }

    @Test
    void update_clearBoth_deletesOldFileOnlyAfterCommit() {
        Post post = givenPost();

        postService.update(AUTHOR, POST_ID, edit(EditAction.CLEAR, null, EditAction.CLEAR, null));

        assertThat(post.getImagePath()).isNull();
        assertThat(post.getTripSnapshot()).isNull();
        verify(fileStorage, never()).delete(any());
        complete(TransactionSynchronization.STATUS_COMMITTED);
        verify(fileStorage).delete(OLD_PATH);
    }

    @Test
    void update_replaceBoth_commitDeletesOldFile() {
        Post post = givenPost();
        given(tripSnapshotAssembler.assemble(TRIP_ID)).willReturn(snapshot());
        given(fileStorage.store(IMAGE)).willReturn(NEW_PATH);

        postService.update(AUTHOR, POST_ID, edit(EditAction.REPLACE, TRIP_ID, EditAction.REPLACE, IMAGE));
        complete(TransactionSynchronization.STATUS_COMMITTED);

        assertThat(post.getImagePath()).isEqualTo(NEW_PATH);
        assertThat(post.getTripSnapshot()).contains("지금 일정");
        verify(tripAccessService).requireOwner(TRIP_ID, AUTHOR);
        verify(fileStorage).delete(OLD_PATH);
        verify(fileStorage, never()).delete(NEW_PATH);
    }

    @Test
    void update_replaceImage_rollbackDeletesNewFileAndKeepsOld() {
        givenPost();
        given(fileStorage.store(IMAGE)).willReturn(NEW_PATH);

        postService.update(AUTHOR, POST_ID, edit(null, null, EditAction.REPLACE, IMAGE));
        complete(TransactionSynchronization.STATUS_ROLLED_BACK);

        verify(fileStorage).delete(NEW_PATH);
        verify(fileStorage, never()).delete(OLD_PATH);
    }

    @Test
    void update_replaceWithoutValue_throwsC001() {
        given(postDao.lockById(POST_ID)).willReturn(post());

        assertCode(() -> postService.update(AUTHOR, POST_ID, edit(EditAction.REPLACE, null, null, null)), ResCode.C001);
        assertCode(() -> postService.update(AUTHOR, POST_ID, edit(null, null, EditAction.REPLACE, null)), ResCode.C001);
        assertCode(() -> postService.update(AUTHOR, POST_ID, edit(null, null, EditAction.REPLACE, EMPTY_IMAGE)),
                ResCode.C001);
        verify(postDao, never()).update(any());
    }

    @Test
    void update_notAuthor_throwsA004() {
        given(postDao.lockById(POST_ID)).willReturn(post());

        assertCode(() -> postService.update(OTHER, POST_ID, edit(null, null, EditAction.REPLACE, IMAGE)), ResCode.A004);
        verify(postDao, never()).update(any());
        verifyNoInteractions(fileStorage);
    }

    @Test
    void update_missingPost_throwsP001() {
        assertCode(() -> postService.update(AUTHOR, POST_ID, edit(null, null, null, null)), ResCode.P001);
    }

    // ---------- 삭제 ----------

    @Test
    void delete_author_deletesFileAfterCommit() {
        given(postDao.lockById(POST_ID)).willReturn(post());

        postService.delete(AUTHOR, POST_ID);

        verify(postDao).softDelete(POST_ID);
        verifyNoInteractions(fileStorage);
        complete(TransactionSynchronization.STATUS_COMMITTED);
        verify(fileStorage).delete(OLD_PATH);
    }

    @Test
    void delete_notAuthorOrMissing_isRefused() {
        assertCode(() -> postService.delete(AUTHOR, POST_ID), ResCode.P001);
        given(postDao.lockById(POST_ID)).willReturn(post());
        assertCode(() -> postService.delete(OTHER, POST_ID), ResCode.A004);
        verify(postDao, never()).softDelete(any());
    }

    @Test
    void deleteAllByAuthor_deletesFilesOnlyAfterCommit() {
        given(postDao.lockImagePathsByMno(AUTHOR)).willReturn(List.of(OLD_PATH, NEW_PATH));

        postService.deleteAllByAuthor(AUTHOR);

        verify(postDao).deleteByMno(AUTHOR);
        verifyNoInteractions(fileStorage);
        complete(TransactionSynchronization.STATUS_COMMITTED);
        verify(fileStorage).delete(OLD_PATH);
        verify(fileStorage).delete(NEW_PATH);
    }

    @Test
    void deleteAllByAuthor_rollback_keepsFiles() {
        given(postDao.lockImagePathsByMno(AUTHOR)).willReturn(List.of(OLD_PATH));

        postService.deleteAllByAuthor(AUTHOR);

        complete(TransactionSynchronization.STATUS_ROLLED_BACK);
        verify(fileStorage, never()).delete(OLD_PATH);
    }

    private static PostUpdateRequest edit(EditAction tripAction, Long tripId, EditAction imageAction,
                                          MockMultipartFile image) {
        return new PostUpdateRequest("새 제목", "새 본문", tripAction, tripId, imageAction, image);
    }

    private static Post post() {
        Post post = Post.newPost(AUTHOR, "제목", "본문", OLD_PATH, OLD_SNAPSHOT);
        post.setPostId(POST_ID);
        return post;
    }

    private Post givenPost() {
        Post post = post();
        given(postDao.lockById(POST_ID)).willReturn(post);
        given(postDao.findDetail(POST_ID)).willReturn(new PostDetailRow());
        return post;
    }

    private void givenInsertAndDetail() {
        willAnswer(call -> {
            call.<Post>getArgument(0).setPostId(POST_ID);
            return 1;
        }).given(postDao).insert(any());
        given(postDao.findDetail(POST_ID)).willReturn(new PostDetailRow());
    }

    private Post insertedPost() {
        ArgumentCaptor<Post> saved = ArgumentCaptor.forClass(Post.class);
        verify(postDao).insert(saved.capture());
        return saved.getValue();
    }

    private static TripSnapshot snapshot() {
        return new TripSnapshot("지금 일정", START, START, LocalDateTime.of(2026, 12, 18, 10, 0), List.of());
    }

    private static void complete(int status) {
        TransactionSynchronizationManager.getSynchronizations().forEach(callback -> callback.afterCompletion(status));
    }

    private static void assertCode(ThrowingCallable call, ResCode expected) {
        assertThatThrownBy(call).isInstanceOfSatisfying(BusinessException.class,
                e -> assertThat(e.getResCode()).isEqualTo(expected));
    }
}
