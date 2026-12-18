package com.ssafy.tastesync.model.service.file;

import org.springframework.web.multipart.MultipartFile;

/**
 * 사진 파일 저장소. DB 트랜잭션과 따로 움직이므로, 취소되거나 커밋된 뒤의 정리는 부르는 쪽이 한다.
 */
public interface FileStorage {

    /**
     * 사진을 검사하고 새 이름으로 저장한다.
     * @return upload.dir 기준 상대 경로 (DB 에 저장하는 값)
     * @throws com.ssafy.tastesync.common.BusinessException JPEG·PNG 가 아니거나 5MB 를 넘으면 F002, 저장하지 못하면 F001
     */
    String store(MultipartFile image);

    /**
     * 저장한 사진을 지운다. path 가 null 이거나 파일이 이미 없으면 아무것도 하지 않는다.
     * 커밋된 뒤에 부르므로 지우지 못해도 예외를 던지지 않고 로그만 남긴다.
     */
    void delete(String path);
}
