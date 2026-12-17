import http from '@/api/http'

/**
 * F14 관광지 동기화 (B 담당 API). S09 관리자 화면이 쓴다. ADMIN 만 부를 수 있다(아니면 403 A004).
 * 함수 이름은 백엔드 AdminAttractionSyncController 메서드와 같다.
 */

/** 동기화는 시도 크기에 따라 1분을 넘길 수 있어 공통 제한(40초) 대신 10분을 쓴다. */
const SYNC_TIMEOUT = 600_000

/**
 * 시도 하나를 동기화한다. fullSync 면 처음부터 받는다.
 * 성공하면 { syncId, sidoCode, status, fetchedCount, insertedCount, updatedCount, skippedCount }
 * 실패: 400 G002(없는 시도), 409 G004(같은 시도 실행 중), 502 G003(관광공사 API 오류)
 */
export function sync(sidoCode, fullSync) {
  return http.post('/admin/attraction-syncs', { sidoCode, fullSync }, { timeout: SYNC_TIMEOUT })
}

/**
 * 최근 기록, 시작 시각 내림차순. 기본 20건.
 * [{ syncId, sidoCode, status(RUNNING|SUCCESS|FAILED), requestedBy, startedAt, finishedAt,
 *    insertedCount, updatedCount, skippedCount, errorMessage }]
 */
export function getLogs(size = 20) {
  return http.get('/admin/attraction-syncs', { params: { size } })
}
