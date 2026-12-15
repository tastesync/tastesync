/**
 * 카카오맵 JS SDK 를 한 번만 불러온다. (F05 지도, S03 직접 추가 창의 주소 검색)
 * - 키는 VITE_KAKAO_MAP_KEY (JavaScript 키). 개발은 frontend/.env, 배포는 루트 .env 의 KAKAO_MAP_KEY 가 빌드 인자로 들어온다.
 * - 카카오 개발자 콘솔의 Web 플랫폼에 등록한 도메인에서만 동작한다. (지금은 localhost:5173)
 * - services 라이브러리를 함께 불러 주소 → 좌표 변환(Geocoder)에 쓴다.
 * - 키가 없거나 불러오지 못하면 reject 한다. 화면은 지도 자리에 안내 문구를 보여주고 나머지 기능은 그대로 쓴다.
 */
const SDK_URL = 'https://dapi.kakao.com/v2/maps/sdk.js'

let loading = null

export function loadKakaoMaps() {
  if (window.kakao?.maps?.LatLng) return Promise.resolve(window.kakao)
  if (loading) return loading

  const appKey = import.meta.env.VITE_KAKAO_MAP_KEY
  if (!appKey) return Promise.reject(new Error('VITE_KAKAO_MAP_KEY 가 비어 있습니다.'))

  loading = new Promise((resolve, reject) => {
    const script = document.createElement('script')
    script.src = `${SDK_URL}?appkey=${encodeURIComponent(appKey)}&autoload=false&libraries=services`
    script.async = true
    script.onload = () => {
      if (!window.kakao?.maps) {
        reject(new Error('카카오맵 SDK 를 불러오지 못했습니다.'))
        return
      }
      window.kakao.maps.load(() => resolve(window.kakao))
    }
    script.onerror = () => reject(new Error('카카오맵 SDK 를 불러오지 못했습니다.'))
    document.head.appendChild(script)
  }).catch((error) => {
    loading = null // 다음에 다시 시도할 수 있게 비운다.
    throw error
  })
  return loading
}

/**
 * 주소로 좌표를 찾는다. 결과는 [{ address, latitude, longitude }] (최대 10개, 없으면 빈 배열).
 * 도로명 주소가 있으면 도로명을, 없으면 지번 주소를 보여준다.
 */
export async function searchAddress(query) {
  const kakao = await loadKakaoMaps()
  const geocoder = new kakao.maps.services.Geocoder()
  return new Promise((resolve, reject) => {
    geocoder.addressSearch(query, (results, status) => {
      if (status === kakao.maps.services.Status.ZERO_RESULT) {
        resolve([])
        return
      }
      if (status !== kakao.maps.services.Status.OK) {
        reject(new Error('주소를 찾지 못했습니다.'))
        return
      }
      resolve(
        results.slice(0, 10).map((result) => ({
          address: result.road_address?.address_name || result.address_name,
          latitude: Number(result.y),
          longitude: Number(result.x),
        })),
      )
    })
  })
}
