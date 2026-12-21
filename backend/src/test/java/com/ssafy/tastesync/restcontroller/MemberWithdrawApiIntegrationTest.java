package com.ssafy.tastesync.restcontroller;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;

import com.ssafy.tastesync.model.dao.MemberDao;
import com.ssafy.tastesync.model.dao.PostDao;
import com.ssafy.tastesync.model.dao.TripDao;
import com.ssafy.tastesync.model.dao.TripDayDao;
import com.ssafy.tastesync.model.dao.TripMemberDao;
import com.ssafy.tastesync.model.dao.TripPreferenceDao;
import com.ssafy.tastesync.model.dto.Member;
import com.ssafy.tastesync.model.dto.Post;
import com.ssafy.tastesync.model.dto.Trip;
import com.ssafy.tastesync.model.dto.TripDay;
import com.ssafy.tastesync.model.dto.TripMember;
import com.ssafy.tastesync.model.dto.TripPreference;
import com.ssafy.tastesync.model.dto.enums.TripRole;
import com.ssafy.tastesync.security.JwtTokenProvider;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * 탈퇴(F1308)를 실제 서버와 MySQL 로 확인한다. 외래 키, 사진 파일, 탈퇴한 회원의 토큰까지 본다.
 * 요청이 따로 커밋되므로 롤백하지 않고, 만든 행은 끝나고 직접 지운다. 사진은 임시 폴더에 둔다.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT, properties = "server.address=127.0.0.1")
@ActiveProfiles("test")
class MemberWithdrawApiIntegrationTest {

    private static final int SIDO_CODE = 39;
    private static final LocalDate START = LocalDate.of(2026, 12, 24);
    private static final String PASSWORD = "password123";

    @TempDir
    static Path uploadDir;

    @DynamicPropertySource
    static void uploadDir(DynamicPropertyRegistry registry) {
        registry.add("upload.dir", () -> uploadDir.toString());
    }

    @Autowired
    private Environment environment;
    @Autowired
    private JwtTokenProvider jwtTokenProvider;
    @Autowired
    private JsonMapper jsonMapper;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private MemberDao memberDao;
    @Autowired
    private PostDao postDao;
    @Autowired
    private TripDao tripDao;
    @Autowired
    private TripDayDao tripDayDao;
    @Autowired
    private TripMemberDao tripMemberDao;
    @Autowired
    private TripPreferenceDao tripPreferenceDao;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    private final List<String> emails = new ArrayList<>();
    private boolean sidoInserted;
    private Long tripId;
    private Member owner;
    private Member guest;
    private RestClient client;

    @BeforeEach
    void setUp() {
        sidoInserted = jdbcTemplate.update(
                "INSERT IGNORE INTO sidos (sido_code, sido_name) VALUES (?, ?)", SIDO_CODE, "제주도") > 0;
        owner = member();
        guest = member();
        Trip trip = Trip.newTrip(owner.getMno(), "제주 여행", START, START, SIDO_CODE, null);
        tripDao.insert(trip);
        tripId = trip.getTripId();
        tripDayDao.insertAll(List.of(TripDay.of(tripId, 1, START)));
        jdbcTemplate.update("""
                INSERT INTO trip_items (day_id, place_name, sort_order)
                SELECT day_id, '함께 고른 곳', 1 FROM trip_days WHERE trip_id = ?""", tripId);
        tripMemberDao.insert(TripMember.of(tripId, owner.getMno(), TripRole.OWNER));
        tripMemberDao.insert(TripMember.of(tripId, guest.getMno(), TripRole.MEMBER));
        tripPreferenceDao.upsert(TripPreference.of(tripId, guest.getMno(), "NATURE,CAFE"));
        client = RestClient.builder()
                .baseUrl("http://127.0.0.1:" + environment.getProperty("local.server.port"))
                .requestFactory(new JdkClientHttpRequestFactory())
                .build();
    }

    @AfterEach
    void cleanUp() {
        jdbcTemplate.update("DELETE FROM trips WHERE trip_id = ?", tripId);
        for (String email : emails) {
            jdbcTemplate.update("DELETE p FROM posts p JOIN members m ON m.mno = p.mno WHERE m.email = ?", email);
            jdbcTemplate.update("DELETE FROM members WHERE email = ?", email);
        }
        if (sidoInserted) {
            jdbcTemplate.update("DELETE FROM sidos WHERE sido_code = ?", SIDO_CODE);
        }
    }

    @Test
    void withdraw_guest_deletesOwnDataAndKeepsTrip() throws IOException {
        Path photo = photo("posts/mine.jpg");
        Path othersPhoto = photo("posts/others.jpg");
        post(guest, "posts/mine.jpg");
        postDao.softDelete(post(guest, null)); // 삭제된 글도 회원을 참조한다.
        Long othersPost = post(owner, "posts/others.jpg");

        withdraw(guest, PASSWORD, "S000");

        assertThat(count("members", guest)).isZero();
        assertThat(count("posts", guest)).isZero();
        assertThat(count("trip_members", guest)).isZero();
        assertThat(count("trip_preferences", guest)).isZero();
        assertThat(photo).doesNotExist();

        JsonNode trip = send(HttpMethod.GET, "/api/trips/" + tripId, owner, null, "S000");
        assertThat(trip.path("members").size()).isEqualTo(1);
        assertThat(trip.path("days").path(0).path("items").size()).isEqualTo(1);
        assertThat(postDao.findDetail(othersPost)).isNotNull();
        assertThat(othersPhoto).exists();
    }

    @Test
    void withdraw_success_refusesOldTokenAndAllowsSignUpAgain() {
        withdraw(guest, PASSWORD, "S000");

        // 막지 않으면 목록은 200, 여행 만들기는 외래 키 오류(C999)가 된다.
        send(HttpMethod.GET, "/api/trips", guest, null, "A003");
        send(HttpMethod.POST, "/api/trips", guest, Map.of("title", "새 여행", "startDate", "2026-12-24",
                "endDate", "2026-12-24", "sidoCode", SIDO_CODE), "A003");
        withdraw(guest, PASSWORD, "A003");
        // 공개 API 는 예전 토큰이 붙어 와도 볼 수 있다.
        send(HttpMethod.GET, "/api/posts", guest, null, "S000");

        Map<String, String> login = Map.of("email", guest.getEmail(), "password", PASSWORD);
        send(HttpMethod.POST, "/api/auth/login", null, login, "A005");
        send(HttpMethod.POST, "/api/members", null,
                Map.of("email", guest.getEmail(), "password", PASSWORD, "name", "다시"), "S000");
        send(HttpMethod.POST, "/api/auth/login", null, login, "S000");
        send(HttpMethod.GET, "/api/trips", guest, null, "A003");
    }

    @Test
    void withdraw_refused_keepsEverything() throws IOException {
        Path photo = photo("posts/kept.jpg");
        post(guest, "posts/kept.jpg");

        withdraw(null, PASSWORD, "A001");
        withdraw(guest, "", "C001");
        withdraw(guest, "wrong-password", "M003");
        withdraw(owner, PASSWORD, "M004");
        jdbcTemplate.update("UPDATE members SET role = 'ADMIN' WHERE mno = ?", guest.getMno());
        withdraw(guest, PASSWORD, "A004");

        assertThat(count("members", owner)).isEqualTo(1);
        assertThat(count("members", guest)).isEqualTo(1);
        assertThat(count("posts", guest)).isEqualTo(1);
        assertThat(count("trip_members", guest)).isEqualTo(1);
        assertThat(photo).exists();
    }

    private void withdraw(Member member, String password, String expectedCode) {
        send(HttpMethod.DELETE, "/api/members/me", member, Map.of("password", password), expectedCode);
    }

    /** 요청을 보내 resCode 를 확인하고 data.body 를 돌려준다. */
    private JsonNode send(HttpMethod method, String path, Member member, Object body, String expectedCode) {
        RestClient.RequestBodySpec request = client.method(method).uri(path);
        if (member != null) {
            request.header(HttpHeaders.AUTHORIZATION,
                    "Bearer " + jwtTokenProvider.createAccessToken(member.getMno(), "USER"));
        }
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).body(body);
        }
        String json = request.exchange((req, response) -> new String(response.getBody().readAllBytes(), "UTF-8"));
        JsonNode response = jsonMapper.readTree(json);
        assertThat(response.path("resCode").asString()).as(json).isEqualTo(expectedCode);
        return response.path("data").path("body");
    }

    private int count(String table, Member member) {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + table + " WHERE mno = ?", Integer.class,
                member.getMno());
    }

    private Long post(Member author, String imagePath) {
        Post post = Post.newPost(author.getMno(), "제목", "본문", imagePath, null);
        postDao.insert(post);
        return post.getPostId();
    }

    private static Path photo(String path) throws IOException {
        Path file = uploadDir.resolve(path);
        Files.createDirectories(file.getParent());
        return Files.write(file, new byte[] {1});
    }

    private Member member() {
        Member member = Member.newUser("withdraw-" + UUID.randomUUID() + "@example.com",
                passwordEncoder.encode(PASSWORD), "탈퇴");
        memberDao.insert(member);
        emails.add(member.getEmail());
        return member;
    }
}
