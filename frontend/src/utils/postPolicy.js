/**
 * 게시글 입력 제한. 서버(PostCreateRequest, LocalFileStorage)와 같은 값을 쓴다. 서버 값을 바꾸면 여기도 바꾼다.
 * 운영 nginx 는 6MB 가 넘는 요청을 서버보다 먼저 막아 F002 안내가 나오지 않으므로, 사진은 보내기 전에 여기서 검사한다.
 */
export const MAX_TITLE_LENGTH = 100
export const MAX_CONTENT_LENGTH = 5000
export const IMAGE_TYPES = ['image/jpeg', 'image/png']
export const IMAGE_ERROR = 'JPG, PNG 5MB 이하만 올릴 수 있어요'

const MAX_IMAGE_BYTES = 5 * 1024 * 1024

export function isAllowedImage(file) {
  return IMAGE_TYPES.includes(file.type) && file.size > 0 && file.size <= MAX_IMAGE_BYTES
}

/** 서버의 imagePath(상대 경로) → 화면에서 쓰는 주소. 사진이 없으면 null */
export function toImageUrl(imagePath) {
  return imagePath ? `/uploads/${imagePath}` : null
}
