package com.ssafy.tastesync.restcontroller;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

import com.ssafy.tastesync.model.dao.MemberDao;
import com.ssafy.tastesync.model.dao.TripDao;
import com.ssafy.tastesync.model.dao.TripDayDao;
import com.ssafy.tastesync.model.dao.TripMemberDao;
import com.ssafy.tastesync.model.dto.Member;
import com.ssafy.tastesync.model.dto.Trip;
import com.ssafy.tastesync.model.dto.TripDay;
import com.ssafy.tastesync.model.dto.TripMember;
import com.ssafy.tastesync.model.dto.enums.TripRole;
import com.ssafy.tastesync.security.JwtTokenProvider;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * 실제 서버를 띄워 multipart 요청(POST·PUT)과 사진 파일이 커밋에 맞춰 남고 지워지는지 확인한다.
 * 요청이 따로 커밋되므로 롤백하지 않고, 만든 행은 끝나고 직접 지운다. 사진은 임시 폴더에 저장한다.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT, properties = "server.address=127.0.0.1")
@ActiveProfiles("test")
class PostApiIntegrationTest {

    private static final int SIDO_CODE = 39;
    private static final LocalDate START = LocalDate.of(2026, 12, 24);
    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 1, 2, 3, 4, 5};

    @TempDir
    static Path uploadDir;

    @DynamicPropertySource
    static void uploadDir(DynamicPropertyRegistry registry) {
        registry.add("upload.dir", () -> uploadDir.toString());
    }

    @Autowired
    private org.springframework.core.env.Environment environment;
    @Autowired
    private JwtTokenProvider jwtTokenProvider;
    @Autowired
    private JsonMapper jsonMapper;
    @Autowired
    private MemberDao memberDao;
    @Autowired
    private TripDao tripDao;
    @Autowired
    private TripDayDao tripDayDao;
    @Autowired
    private TripMemberDao tripMemberDao;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    private final List<Long> memberNos = new ArrayList<>();
    private boolean sidoInserted;
    private Long tripId;
    private Long author;
    private Long other;
    private RestClient client;

    @BeforeEach
    void setUp() {
        sidoInserted = jdbcTemplate.update(
                "INSERT IGNORE INTO sidos (sido_code, sido_name) VALUES (?, ?)", SIDO_CODE, "제주도") > 0;
        author = member();
        other = member();
        Trip trip = Trip.newTrip(author, "제주 여행", START, START, SIDO_CODE, null);
        tripDao.insert(trip);
        tripId = trip.getTripId();
        tripDayDao.insertAll(List.of(TripDay.of(tripId, 1, START)));
        tripMemberDao.insert(TripMember.of(tripId, author, TripRole.OWNER));
        tripMemberDao.insert(TripMember.of(tripId, other, TripRole.MEMBER));
        client = RestClient.builder()
                .baseUrl("http://127.0.0.1:" + environment.getProperty("local.server.port"))
                .requestFactory(new JdkClientHttpRequestFactory())
                .build();
    }

    @AfterEach
    void cleanUp() {
        memberNos.forEach(mno -> jdbcTemplate.update("DELETE FROM posts WHERE mno = ?", mno));
        jdbcTemplate.update("DELETE FROM trips WHERE trip_id = ?", tripId);
        memberNos.forEach(mno -> jdbcTemplate.update("DELETE FROM members WHERE mno = ?", mno));
        if (sidoInserted) {
            jdbcTemplate.update("DELETE FROM sidos WHERE sido_code = ?", SIDO_CODE);
        }
    }

    @Test
    void post_createUpdateDelete_keepsFilesInStepWithCommits() throws IOException {
        MultiValueMap<String, Object> form = form("제목", "본문");
        form.add("tripId", tripId);
        form.add("image", image(JPEG));
        JsonNode created = send(HttpMethod.POST, "/api/posts", author, form, "S000");
        String path = "/api/posts/" + created.path("postId").asLong();
        String firstImage = created.path("imagePath").asString();
        assertThat(files()).containsExactly(firstImage);
        assertThat(created.path("trip").path("title").asString()).isEqualTo("제주 여행");

        // 여행 이름을 바꿔도 글의 일정은 그대로이고, 로그인 없이 볼 수 있다.
        tripDao.update(tripId, "바뀐 여행", null);
        JsonNode kept = send(HttpMethod.PUT, path, author, form("새 제목", "본문"), "S000");
        assertThat(kept.path("imagePath").asString()).isEqualTo(firstImage);
        assertThat(send(HttpMethod.GET, path, null, null, "S000").path("trip").path("title").asString())
                .isEqualTo("제주 여행");

        MultiValueMap<String, Object> replace = form("새 제목", "본문");
        replace.add("tripAction", "REPLACE");
        replace.add("tripId", tripId);
        replace.add("imageAction", "REPLACE");
        replace.add("image", image(JPEG));
        JsonNode replaced = send(HttpMethod.PUT, path, author, replace, "S000");
        assertThat(replaced.path("trip").path("title").asString()).isEqualTo("바뀐 여행");
        assertThat(replaced.path("imagePath").asString()).isNotEqualTo(firstImage);
        assertThat(files()).containsExactly(replaced.path("imagePath").asString());

        MultiValueMap<String, Object> clearTrip = form("새 제목", "본문");
        clearTrip.add("tripAction", "CLEAR");
        assertThat(send(HttpMethod.PUT, path, author, clearTrip, "S000").path("trip").isNull()).isTrue();

        send(HttpMethod.DELETE, path, other, null, "A004");
        assertThat(files()).hasSize(1);
        send(HttpMethod.DELETE, path, author, null, "S000");
        assertThat(files()).isEmpty();
        send(HttpMethod.GET, path, null, null, "P001");
        send(HttpMethod.DELETE, path, author, null, "P001");
    }

    @Test
    void post_rejectedRequests_returnCodesAndLeaveNoFile() throws IOException {
        send(HttpMethod.POST, "/api/posts", null, form("제목", "본문"), "A001");
        send(HttpMethod.POST, "/api/posts", author, form(" ", "본문"), "C001");

        MultiValueMap<String, Object> notOwner = form("제목", "본문");
        notOwner.add("tripId", tripId);
        notOwner.add("image", image(JPEG));
        send(HttpMethod.POST, "/api/posts", other, notOwner, "A004");

        MultiValueMap<String, Object> notImage = form("제목", "본문");
        notImage.add("image", image("GIF89a....".getBytes()));
        send(HttpMethod.POST, "/api/posts", author, notImage, "F002");

        Long postId = send(HttpMethod.POST, "/api/posts", author, form("제목", "본문"), "S000").path("postId").asLong();
        MultiValueMap<String, Object> wrongAction = form("제목", "본문");
        wrongAction.add("imageAction", "REMOVE");
        send(HttpMethod.PUT, "/api/posts/" + postId, author, wrongAction, "C001");

        assertThat(files()).isEmpty();
    }

    /** 제한을 크게 넘는 파일도 연결이 끊기지 않고 F002 로 안내해야 한다. */
    @Test
    void create_imageFarOverLimit_returnsF002() throws IOException {
        MultiValueMap<String, Object> form = form("제목", "본문");
        form.add("image", image(Arrays.copyOf(JPEG, 20 * 1024 * 1024)));

        send(HttpMethod.POST, "/api/posts", author, form, "F002");
        assertThat(files()).isEmpty();
    }

    @Test
    void getPosts_withoutPageAndSize_isPublic() {
        JsonNode page = send(HttpMethod.GET, "/api/posts", null, null, "S000");

        assertThat(page.path("page").asInt()).isEqualTo(1);
        assertThat(page.path("size").asInt()).isEqualTo(10);
    }

    /** 요청을 보내 resCode 를 확인하고 data.body 를 돌려준다. */
    private JsonNode send(HttpMethod method, String path, Long mno, MultiValueMap<String, Object> form,
                          String expectedCode) {
        RestClient.RequestBodySpec request = client.method(method).uri(path);
        if (mno != null) {
            request.header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtTokenProvider.createAccessToken(mno, "USER"));
        }
        if (form != null) {
            request.contentType(MediaType.MULTIPART_FORM_DATA).body(form);
        }
        String json = request.exchange((req, response) -> new String(response.getBody().readAllBytes(), "UTF-8"));
        JsonNode response = jsonMapper.readTree(json);
        assertThat(response.path("resCode").asString()).as(json).isEqualTo(expectedCode);
        return response.path("data").path("body");
    }

    private static MultiValueMap<String, Object> form(String title, String content) {
        MultiValueMap<String, Object> form = new LinkedMultiValueMap<>();
        form.add("title", title);
        form.add("content", content);
        return form;
    }

    private static ByteArrayResource image(byte[] bytes) {
        return new ByteArrayResource(bytes) {
            @Override
            public String getFilename() {
                return "photo.jpg";
            }
        };
    }

    /** 업로드 폴더에 남은 파일의 상대 경로. */
    private static List<String> files() throws IOException {
        try (Stream<Path> paths = Files.walk(uploadDir)) {
            return paths.filter(Files::isRegularFile).map(path -> uploadDir.relativize(path).toString()).toList();
        }
    }

    private Long member() {
        Member member = Member.newUser("post-" + UUID.randomUUID() + "@example.com",
                "$2a$10$dummyhashdummyhashdummyhashdummyhashdummyhashdummyha", "게시판");
        memberDao.insert(member);
        memberNos.add(member.getMno());
        return member.getMno();
    }
}
