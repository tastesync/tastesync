package com.ssafy.tastesync.model.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import com.ssafy.tastesync.common.BusinessException;
import com.ssafy.tastesync.common.PageResponse;
import com.ssafy.tastesync.common.ResCode;
import com.ssafy.tastesync.model.dao.PostDao;
import com.ssafy.tastesync.model.dto.Post;
import com.ssafy.tastesync.model.dto.PostDetailRow;
import com.ssafy.tastesync.model.dto.request.PostCreateRequest;
import com.ssafy.tastesync.model.dto.request.PostSearchRequest;
import com.ssafy.tastesync.model.dto.request.PostUpdateRequest;
import com.ssafy.tastesync.model.dto.response.PostDetailResponse;
import com.ssafy.tastesync.model.dto.response.PostSummaryResponse;
import com.ssafy.tastesync.model.dto.response.TripSnapshot;
import com.ssafy.tastesync.model.service.file.FileStorage;

import lombok.RequiredArgsConstructor;
import tools.jackson.databind.json.JsonMapper;

/**
 * 게시판 (설계 3.8, 4.12~4.14).
 * 사진 파일은 DB 트랜잭션으로 되돌릴 수 없으므로, 권한 검사와 스냅샷을 먼저 끝내고 사진을 저장한 뒤
 * 트랜잭션이 끝날 때 필요 없어진 파일을 지운다. (cleanupFiles)
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BasicPostService implements PostService {

    static final int DEFAULT_PAGE_SIZE = 10;
    static final int MAX_PAGE_SIZE = 50;

    private final PostDao postDao;
    private final TripAccessService tripAccessService;
    private final TripSnapshotAssembler tripSnapshotAssembler;
    private final FileStorage fileStorage;
    private final JsonMapper jsonMapper;

    @Override
    public PageResponse<PostSummaryResponse> getPosts(PostSearchRequest condition) {
        int page = condition.page() == null || condition.page() < 1 ? 1 : condition.page();
        int size = condition.size() == null || condition.size() < 1
                ? DEFAULT_PAGE_SIZE : Math.min(condition.size(), MAX_PAGE_SIZE);
        long offset = (long) (page - 1) * size;
        if (offset > Integer.MAX_VALUE) {
            throw new BusinessException(ResCode.C001);
        }
        String keyword = condition.keyword() == null || condition.keyword().isBlank() ? null : condition.keyword().trim();

        List<PostSummaryResponse> items = postDao.findPage(keyword, size, (int) offset).stream()
                .map(PostSummaryResponse::from)
                .toList();
        return PageResponse.of(items, page, size, postDao.count(keyword));
    }

    @Override
    public PostDetailResponse getDetail(Long postId) {
        PostDetailRow row = postDao.findDetail(postId);
        if (row == null) {
            throw new BusinessException(ResCode.P001);
        }
        TripSnapshot trip = row.getTripSnapshot() == null
                ? null : jsonMapper.readValue(row.getTripSnapshot(), TripSnapshot.class);
        return PostDetailResponse.of(row, trip);
    }

    @Override
    @Transactional
    public PostDetailResponse create(Long mno, PostCreateRequest request) {
        String tripSnapshot = request.tripId() == null ? null : captureTrip(request.tripId(), mno);
        String imagePath = null;
        if (hasFile(request.image())) {
            imagePath = fileStorage.store(request.image());
            cleanupFiles(imagePath, null);
        }
        Post post = Post.newPost(mno, request.title().trim(), request.content(), imagePath, tripSnapshot);
        postDao.insert(post);
        return getDetail(post.getPostId());
    }

    @Override
    @Transactional
    public PostDetailResponse update(Long mno, Long postId, PostUpdateRequest request) {
        Post post = requirePost(postId);
        requireAuthor(post, mno);
        post.setTitle(request.title().trim());
        post.setContent(request.content());
        changeSnapshot(post, request, mno);
        changeImage(post, request);
        postDao.update(post);
        return getDetail(postId);
    }

    @Override
    @Transactional
    public void delete(Long mno, Long postId) {
        Post post = requirePost(postId);
        requireAuthor(post, mno);
        postDao.softDelete(postId);
        cleanupFiles(null, post.getImagePath());
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void deleteAllByAuthor(Long mno) {
        List<String> imagePaths = postDao.lockImagePathsByMno(mno);
        postDao.deleteByMno(mno);
        imagePaths.forEach(path -> cleanupFiles(null, path));
    }

    private Post requirePost(Long postId) {
        Post post = postDao.lockById(postId);
        if (post == null) {
            throw new BusinessException(ResCode.P001);
        }
        return post;
    }

    private static void requireAuthor(Post post, Long mno) {
        if (!post.isWrittenBy(mno)) {
            throw new BusinessException(ResCode.A004);
        }
    }

    private void changeSnapshot(Post post, PostUpdateRequest request, Long mno) {
        switch (request.tripAction()) {
            case KEEP -> { }
            case CLEAR -> post.setTripSnapshot(null);
            case REPLACE -> {
                if (request.tripId() == null) {
                    throw new BusinessException(ResCode.C001);
                }
                post.setTripSnapshot(captureTrip(request.tripId(), mno));
            }
        }
    }

    private void changeImage(Post post, PostUpdateRequest request) {
        String oldPath = post.getImagePath();
        switch (request.imageAction()) {
            case KEEP -> { }
            case CLEAR -> {
                post.setImagePath(null);
                cleanupFiles(null, oldPath);
            }
            case REPLACE -> {
                if (!hasFile(request.image())) {
                    throw new BusinessException(ResCode.C001);
                }
                String newPath = fileStorage.store(request.image());
                cleanupFiles(newPath, oldPath);
                post.setImagePath(newPath);
            }
        }
    }

    /** 방장인지 확인하고 지금 일정을 JSON 으로 만든다. */
    private String captureTrip(Long tripId, Long mno) {
        tripAccessService.requireOwner(tripId, mno);
        return jsonMapper.writeValueAsString(tripSnapshotAssembler.assemble(tripId));
    }

    private static boolean hasFile(MultipartFile image) {
        return image != null && !image.isEmpty();
    }

    /**
     * 트랜잭션이 취소되면 새 파일을, 커밋되면 이전 파일을 지운다.
     * 저장한 뒤 바로 불러야 그다음 작업이 실패해도 새 파일이 남지 않는다.
     */
    private void cleanupFiles(String newPath, String oldPath) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_COMMITTED) {
                    fileStorage.delete(oldPath);
                } else if (status == STATUS_ROLLED_BACK) {
                    fileStorage.delete(newPath);
                }
            }
        });
    }
}
