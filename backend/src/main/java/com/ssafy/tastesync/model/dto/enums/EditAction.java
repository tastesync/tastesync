package com.ssafy.tastesync.model.dto.enums;

/**
 * 게시글을 고칠 때 사진과 첨부 여행을 각각 어떻게 할지. 값이 없으면 KEEP 이다.
 */
public enum EditAction {
    /** 그대로 둔다. */
    KEEP,
    /** 새 사진이나 고른 여행의 지금 일정으로 바꾼다. */
    REPLACE,
    /** 뺀다. */
    CLEAR
}
