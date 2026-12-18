import http from '@/api/http'

/**
 * F13 게시판. 함수 이름은 백엔드 PostController 메서드와 같다.
 * 작성·수정은 사진을 함께 보내므로 multipart 폼(FormData)이다. Content-Type 은 브라우저가 정한다.
 */

/** 로그인 없이. 최신순 { items, page, size, totalCount }. page 는 1부터 */
export function getPosts({ keyword, page, size }) {
  return http.get('/posts', { params: { keyword: keyword || undefined, page, size } })
}

/** 로그인 없이. trip 은 저장해 둔 스냅샷. 없거나 삭제된 글 P001 */
export function getDetail(postId) {
  return http.get(`/posts/${postId}`)
}

/** tripId 는 내가 방장인 여행만(A004). image 는 File. 둘 다 선택 */
export function create({ title, content, tripId, image }) {
  return http.post('/posts', toForm({ title, content, tripId, image }))
}

/** 작성자만. tripAction·imageAction 은 KEEP·REPLACE·CLEAR. REPLACE 면 tripId·image 가 있어야 한다. */
export function update(postId, { title, content, tripAction, tripId, imageAction, image }) {
  return http.put(`/posts/${postId}`, toForm({ title, content, tripAction, tripId, imageAction, image }))
}

/** 작성자만. 사진 파일도 지워진다. */
export function deletePost(postId) {
  return http.delete(`/posts/${postId}`)
}

/** 값이 없는 칸은 보내지 않는다. (FormData 는 null 을 글자 'null' 로 바꾼다) */
function toForm(values) {
  const form = new FormData()
  Object.entries(values).forEach(([name, value]) => {
    if (value != null) form.append(name, value)
  })
  return form
}
