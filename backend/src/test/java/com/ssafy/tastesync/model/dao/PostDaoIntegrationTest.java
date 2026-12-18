package com.ssafy.tastesync.model.dao;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import com.ssafy.tastesync.model.dto.Member;
import com.ssafy.tastesync.model.dto.Post;
import com.ssafy.tastesync.model.dto.PostDetailRow;
import com.ssafy.tastesync.model.dto.PostSummaryRow;

/**
 * 로컬 MySQL tastesync_test DB 에서 게시글 Mapper XML 을 확인한다. 각 테스트는 롤백된다.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class PostDaoIntegrationTest {

    private static final String KEYWORD = "게시판테스트";

    @Autowired
    private PostDao postDao;
    @Autowired
    private MemberDao memberDao;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    private Member author;

    @BeforeEach
    void setUp() {
        author = Member.newUser("post-author@example.com",
                "$2a$10$dummyhashdummyhashdummyhashdummyhashdummyhashdummyha", "작성자");
        memberDao.insert(author);
    }

    @Test
    void insert_thenFindDetail_readsJsonAndAuthor() {
        Long postId = insert(KEYWORD, "posts/a.jpg", "{\"title\": \"제주 여행\"}");

        PostDetailRow row = postDao.findDetail(postId);

        assertThat(row.getAuthorMno()).isEqualTo(author.getMno());
        assertThat(row.getAuthorName()).isEqualTo("작성자");
        assertThat(row.getContent()).isEqualTo("본문");
        assertThat(row.getImagePath()).isEqualTo("posts/a.jpg");
        assertThat(row.getTripSnapshot()).contains("제주 여행");
        assertThat(row.getCreatedAt()).isNotNull();
        assertThat(row.getUpdatedAt()).isNotNull();
    }

    @Test
    void findPage_newestFirst_filtersKeywordAndDeleted() {
        Long older = insert(KEYWORD + " 하나", null, null);
        Long newer = insert("제목 앞 " + KEYWORD, "posts/b.png", "{}");
        Long sameTime = insert(KEYWORD + " 셋", null, null);
        Long deleted = insert(KEYWORD + " 삭제", null, null);
        insert("상관없는 글", null, null);
        setCreatedAt(older, LocalDateTime.of(2026, 12, 1, 10, 0));
        setCreatedAt(newer, LocalDateTime.of(2026, 12, 2, 10, 0));
        setCreatedAt(sameTime, LocalDateTime.of(2026, 12, 2, 10, 0));
        postDao.softDelete(deleted);

        assertThat(postDao.findPage(KEYWORD, 10, 0)).extracting(PostSummaryRow::getPostId)
                .containsExactly(sameTime, newer, older);
        assertThat(postDao.count(KEYWORD)).isEqualTo(3);

        PostSummaryRow second = postDao.findPage(KEYWORD, 1, 1).getFirst();
        assertThat(second.getPostId()).isEqualTo(newer);
        assertThat(second.isHasTrip()).isTrue();
        assertThat(second.getImagePath()).isEqualTo("posts/b.png");
        assertThat(second.getAuthorName()).isEqualTo("작성자");
        assertThat(postDao.findPage(KEYWORD, 1, 0).getFirst().isHasTrip()).isFalse();
    }

    @Test
    void update_changesValues_andCanClearThem() {
        Long postId = insert(KEYWORD, "posts/a.jpg", "{}");
        Post post = postDao.lockById(postId);
        post.setTitle("새 제목");
        post.setImagePath(null);
        post.setTripSnapshot(null);

        assertThat(postDao.update(post)).isEqualTo(1);

        PostDetailRow row = postDao.findDetail(postId);
        assertThat(row.getTitle()).isEqualTo("새 제목");
        assertThat(row.getImagePath()).isNull();
        assertThat(row.getTripSnapshot()).isNull();
    }

    @Test
    void softDelete_hidesPostAndClearsImage_secondTimeIsZero() {
        Long postId = insert(KEYWORD, "posts/a.jpg", null);

        assertThat(postDao.softDelete(postId)).isEqualTo(1);
        assertThat(postDao.softDelete(postId)).isZero();

        assertThat(postDao.findDetail(postId)).isNull();
        assertThat(postDao.lockById(postId)).isNull();
        assertThat(jdbcTemplate.queryForMap("SELECT deleted_at, image_path FROM posts WHERE post_id = ?", postId))
                .satisfies(row -> assertThat(row.get("deleted_at")).isNotNull())
                .containsEntry("image_path", null);
    }

    private Long insert(String title, String imagePath, String tripSnapshot) {
        Post post = Post.newPost(author.getMno(), title, "본문", imagePath, tripSnapshot);
        assertThat(postDao.insert(post)).isEqualTo(1);
        return post.getPostId();
    }

    private void setCreatedAt(Long postId, LocalDateTime createdAt) {
        jdbcTemplate.update("UPDATE posts SET created_at = ? WHERE post_id = ?", createdAt, postId);
    }
}
