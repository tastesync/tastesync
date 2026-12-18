package com.ssafy.tastesync.model.service.file;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import com.ssafy.tastesync.common.BusinessException;
import com.ssafy.tastesync.common.ResCode;

import lombok.extern.slf4j.Slf4j;

/**
 * 사진을 upload.dir/posts 아래에 UUID 이름으로 저장한다. (구현·운영 산출물 5.6절)
 * 화면이 보낸 파일 이름과 Content-Type 은 바꿔 보낼 수 있으므로 쓰지 않고, 파일 앞부분으로 형식을 판단한다.
 */
@Slf4j
@Component
public class LocalFileStorage implements FileStorage {

    static final long MAX_BYTES = 5L * 1024 * 1024;
    private static final String DIRECTORY = "posts";
    private static final byte[] JPEG_SIGNATURE = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    private static final byte[] PNG_SIGNATURE = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};

    private final Path rootPath;

    public LocalFileStorage(@Value("${upload.dir}") String uploadDir) {
        this.rootPath = Path.of(uploadDir).toAbsolutePath().normalize();
    }

    @Override
    public String store(MultipartFile image) {
        if (image.getSize() > MAX_BYTES) {
            throw new BusinessException(ResCode.F002);
        }
        Path target = null;
        try {
            String path = DIRECTORY + "/" + UUID.randomUUID() + verifyFormat(image);
            target = rootPath.resolve(path);
            Files.createDirectories(target.getParent());
            image.transferTo(target);
            return path;
        } catch (IOException e) {
            log.error("사진을 저장하지 못했습니다.", e);
            deleteQuietly(target); // 쓰다 만 파일을 남기지 않는다.
            throw new BusinessException(ResCode.F001);
        }
    }

    @Override
    public void delete(String path) {
        if (path == null) {
            return;
        }
        Path target = rootPath.resolve(path).normalize();
        if (!target.startsWith(rootPath) || target.equals(rootPath)) {
            log.warn("업로드 폴더 밖의 경로라 지우지 않습니다. path={}", path);
            return;
        }
        deleteQuietly(target);
    }

    /** JPEG·PNG 인지 확인하고 확장자를 돌려준다. 아니면 F002. */
    private static String verifyFormat(MultipartFile image) throws IOException {
        byte[] head;
        try (InputStream in = image.getInputStream()) {
            head = in.readNBytes(PNG_SIGNATURE.length);
        }
        if (startsWith(head, JPEG_SIGNATURE)) {
            return ".jpg";
        }
        if (startsWith(head, PNG_SIGNATURE)) {
            return ".png";
        }
        throw new BusinessException(ResCode.F002);
    }

    private static boolean startsWith(byte[] head, byte[] signature) {
        return head.length >= signature.length
                && Arrays.equals(head, 0, signature.length, signature, 0, signature.length);
    }

    private static void deleteQuietly(Path target) {
        if (target == null) {
            return;
        }
        try {
            Files.deleteIfExists(target);
        } catch (IOException e) {
            log.warn("사진 파일을 지우지 못했습니다. path={}", target, e);
        }
    }
}
