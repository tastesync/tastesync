package com.ssafy.tastesync.model.service.file;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import com.ssafy.tastesync.common.BusinessException;
import com.ssafy.tastesync.common.ResCode;

class LocalFileStorageTest {

    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 1, 2, 3, 4, 5};
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 1, 2};

    @TempDir
    private Path tempDir;
    private Path root;
    private LocalFileStorage storage;

    @BeforeEach
    void setUp() {
        root = tempDir.resolve("uploads");
        storage = new LocalFileStorage(root.toString());
    }

    @Test
    void store_jpegAndPng_savesWithUuidNameAndRelativePath() throws IOException {
        // 이름과 Content-Type 이 실제와 달라도 내용으로 확장자를 정한다.
        String jpeg = storage.store(image("../../evil.png", "image/png", JPEG));
        String png = storage.store(image("photo.png", "image/png", PNG));

        assertThat(jpeg).matches("posts/[0-9a-f-]{36}\\.jpg");
        assertThat(png).matches("posts/[0-9a-f-]{36}\\.png");
        assertThat(Files.readAllBytes(root.resolve(jpeg))).isEqualTo(JPEG);
    }

    @Test
    void store_otherFormatOrFakeExtension_throwsF002() {
        assertF002(image("a.gif", "image/gif", "GIF89a....".getBytes()));
        assertF002(image("a.jpg", "image/jpeg", "<script>alert(1)</script>".getBytes()));
        assertF002(image("a.jpg", "image/jpeg", new byte[] {(byte) 0xFF}));
        assertThat(root.resolve("posts")).doesNotExist();
    }

    @Test
    void store_exactly5MbIsAllowed_overIsF002() {
        byte[] limit = Arrays.copyOf(JPEG, (int) LocalFileStorage.MAX_BYTES);
        assertThatCode(() -> storage.store(image("a.jpg", "image/jpeg", limit))).doesNotThrowAnyException();
        assertF002(image("a.jpg", "image/jpeg", Arrays.copyOf(JPEG, limit.length + 1)));
    }

    @Test
    void store_cannotWrite_throwsF001() throws IOException {
        Files.writeString(root, "폴더가 있어야 할 자리에 파일이 있다");

        assertThatThrownBy(() -> storage.store(image("a.jpg", "image/jpeg", JPEG)))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getResCode()).isEqualTo(ResCode.F001));
    }

    @Test
    void delete_existingFile_removesIt_missingOrNullIsIgnored() {
        String path = storage.store(image("a.jpg", "image/jpeg", JPEG));

        storage.delete(path);

        assertThat(root.resolve(path)).doesNotExist();
        assertThatCode(() -> storage.delete(path)).doesNotThrowAnyException();
        assertThatCode(() -> storage.delete(null)).doesNotThrowAnyException();
    }

    @Test
    void delete_pathOutsideRoot_isRefused() throws IOException {
        Path outside = Files.writeString(tempDir.resolve("secret.txt"), "지우면 안 되는 파일");

        storage.delete("../secret.txt");
        storage.delete(outside.toString());

        assertThat(outside).exists();
    }

    private void assertF002(MockMultipartFile image) {
        assertThatThrownBy(() -> storage.store(image))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getResCode()).isEqualTo(ResCode.F002));
    }

    private static MockMultipartFile image(String name, String contentType, byte[] bytes) {
        return new MockMultipartFile("image", name, contentType, bytes);
    }
}
