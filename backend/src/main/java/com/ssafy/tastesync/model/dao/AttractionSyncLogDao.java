package com.ssafy.tastesync.model.dao;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.ssafy.tastesync.model.dto.AttractionSyncLog;

/** attraction_sync_logs (설계 그림 3-17, F14). */
@Mapper
public interface AttractionSyncLogDao {

    /** RUNNING 기록을 넣는다. syncId·startedAt 을 채운다. */
    int insert(AttractionSyncLog log);

    /** 상태·건수·오류·종료 시각을 기록한다. */
    int finish(AttractionSyncLog log);

    /** 같은 시도가 실행 중인지. 30분이 지난 RUNNING 은 실행 중으로 보지 않는다. */
    boolean existsRunning(@Param("sidoCode") Integer sidoCode, @Param("staleMinutes") int staleMinutes);

    /**
     * 실행 중에 서버가 꺼져 남은 RUNNING 중 staleMinutes 가 지난 기록을 FAILED 로 바꾼다 (명세 F14 "실패로 본다").
     * 그림 3-17 에 없는 메서드다 (7일차 안건 Q4).
     */
    int failStale(@Param("staleMinutes") int staleMinutes, @Param("message") String message);

    /** 마지막 SUCCESS 의 시작 시각. 없으면 null. 다음 실행은 이 시각 이후 바뀐 것만 받는다. */
    LocalDateTime findLastSuccessAt(Integer sidoCode);

    /** 최근 시작 순. */
    List<AttractionSyncLog> findRecent(int size);
}
