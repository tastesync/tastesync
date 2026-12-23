<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import * as postApi from '@/api/post'
import * as tripApi from '@/api/trip'
import EditActionTabs from '@/components/post/EditActionTabs.vue'
import TripPickList from '@/components/post/TripPickList.vue'
import { useAuthStore } from '@/stores/auth'
import { takeDraft } from '@/utils/draft'
import { formatMonthDayDot } from '@/utils/format'
import {
  IMAGE_ERROR,
  IMAGE_TYPES,
  MAX_CONTENT_LENGTH,
  MAX_TITLE_LENGTH,
  isAllowedImage,
  toImageUrl,
} from '@/utils/postPolicy'

/**
 * S08-a 글쓰기 (/posts/new) · S08-b 글 수정 (/posts/:postId/edit) (화면 명세서 v4).
 * - 수정할 때 원래 있던 사진과 여행은 각각 유지·바꾸기·빼기를 고른다. 원래 없었으면 글쓰기처럼 바로 넣는다.
 * - 첨부할 여행은 방장인 여행만 고를 수 있다. S03 지도 탭에서 오면(?tripId=) 그 여행을 미리 고른다.
 * - 로그인이 만료돼 저장하지 못했으면 다시 로그인한 뒤 글자 값을 채운다. 사진은 다시 골라야 한다. (utils/draft.js)
 */
const auth = useAuthStore()
const route = useRoute()
const router = useRouter()

const postId = route.params.postId ?? null
const isEdit = postId != null

const original = ref(null)
const trips = ref([])
const ready = ref(false)
const saving = ref(false)
const loadError = ref('')
const errorMsg = ref('')
const tripsError = ref('')
const imageError = ref('')
const notice = ref('')

const form = reactive({ title: '', content: '', tripAction: 'KEEP', tripId: null, imageAction: 'KEEP' })
const image = ref(null)
const imageName = ref('')
const previewUrl = ref(null)
const fileInput = ref(null)

const hadImage = computed(() => Boolean(original.value?.imagePath))
const hadTrip = computed(() => Boolean(original.value?.trip))
/** 새 사진·여행을 고르는 칸을 보일지. 원래 있던 것은 "바꾸기"를 골랐을 때만 보인다. */
const picksImage = computed(() => !hadImage.value || form.imageAction === 'REPLACE')
const picksTrip = computed(() => !hadTrip.value || form.tripAction === 'REPLACE')

async function loadTrips() {
  try {
    trips.value = await tripApi.getMyTrips()
  } catch (failure) {
    tripsError.value = failure.msg
  }
}

/** 내가 방장인 여행일 때만 고른다. */
function selectTrip(tripId) {
  const trip = trips.value.find((candidate) => candidate.tripId === Number(tripId))
  form.tripId = trip?.myRole === 'OWNER' ? trip.tripId : null
}

async function loadOriginal() {
  const [post, member] = await Promise.all([postApi.getDetail(postId), auth.member ?? auth.loadMe()])
  if (post.authorMno !== member?.mno) {
    router.replace(`/posts/${postId}`) // 남의 글은 고칠 수 없다.
    return false
  }
  original.value = post
  form.title = post.title
  form.content = post.content
  return true
}

function restoreDraft({ body }) {
  form.title = body?.title ?? form.title
  form.content = body?.content ?? form.content
  if (hadTrip.value) form.tripAction = body?.tripAction ?? 'KEEP'
  if (hadImage.value) form.imageAction = body?.imageAction ?? 'KEEP'
  if (body?.tripId) selectTrip(body.tripId)
  notice.value = '작성 중이던 내용을 다시 채웠어요. 사진을 골랐다면 다시 골라주세요'
}

onMounted(async () => {
  try {
    const [mine] = await Promise.all([isEdit ? loadOriginal() : true, loadTrips()])
    if (!mine) return
  } catch (failure) {
    loadError.value = failure.resCode === 'P001' ? '글이 없거나 삭제됐어요' : failure.msg
    return
  }
  if (!isEdit && route.query.tripId) selectTrip(route.query.tripId)
  const draft = takeDraft(route.fullPath)
  if (draft) restoreDraft(draft)
  ready.value = true
})

// ---------- 사진 ----------
function setImage(file) {
  if (previewUrl.value) URL.revokeObjectURL(previewUrl.value)
  image.value = file
  previewUrl.value = file ? URL.createObjectURL(file) : null
}
onBeforeUnmount(() => setImage(null))

function changeImage(event) {
  const [file] = event.target.files
  event.target.value = '' // 같은 파일을 다시 골라도 change 가 오게 한다.
  if (!file) return
  imageName.value = file.name
  const allowed = isAllowedImage(file)
  imageError.value = allowed ? '' : IMAGE_ERROR
  setImage(allowed ? file : null)
}

function removeImage() {
  setImage(null)
  imageName.value = ''
  imageError.value = ''
}

// ---------- 저장 ----------
/** 보내기 전에 막을 이유. 없으면 빈 문자열 */
function findProblem() {
  if (!form.title.trim()) return '제목을 입력해주세요'
  if (!form.content.trim()) return '내용을 입력해주세요'
  if (picksImage.value && imageError.value) return '사진을 다시 골라주세요'
  if (hadImage.value && form.imageAction === 'REPLACE' && !image.value) return '바꿀 사진을 골라주세요'
  if (hadTrip.value && form.tripAction === 'REPLACE' && !form.tripId) return '바꿀 여행을 골라주세요'
  return ''
}

function toRequest() {
  const tripId = picksTrip.value ? form.tripId : null
  const file = picksImage.value ? image.value : null
  const request = { title: form.title.trim(), content: form.content, tripId, image: file }
  if (!isEdit) return request
  return {
    ...request,
    // 원래 없던 것은 새로 골랐으면 REPLACE, 아니면 KEEP 이다.
    tripAction: hadTrip.value ? form.tripAction : tripId ? 'REPLACE' : 'KEEP',
    imageAction: hadImage.value ? form.imageAction : file ? 'REPLACE' : 'KEEP',
  }
}

async function submitPost() {
  errorMsg.value = findProblem()
  if (errorMsg.value) return
  saving.value = true
  try {
    const saved = isEdit ? await postApi.update(postId, toRequest()) : await postApi.create(toRequest())
    router.replace(`/posts/${saved.postId}`)
  } catch (failure) {
    if (failure.resCode === 'F002') imageError.value = IMAGE_ERROR
    else if (failure.resCode === 'C001') errorMsg.value = '입력한 값을 다시 확인해주세요'
    else errorMsg.value = failure.msg
  } finally {
    saving.value = false
  }
}

function close() {
  router.push(isEdit ? `/posts/${postId}` : '/posts')
}
</script>

<template>
  <header class="bar">
    <div class="bar-left">
      <button type="button" class="close" aria-label="닫기" :disabled="saving" @click="close">×</button>
      <span>{{ isEdit ? '글 수정' : '글쓰기' }}</span>
    </div>
    <button v-if="ready" type="submit" form="post-form" class="btn btn-primary" :disabled="saving">
      {{ isEdit ? '수정 완료' : '등록' }}
    </button>
  </header>

  <p v-if="loadError" class="error-msg load-error" role="alert">{{ loadError }}</p>

  <form v-else-if="ready" id="post-form" class="editor" novalidate @submit.prevent="submitPost">
    <div class="main">
      <p v-if="notice" class="ok-msg" role="status">{{ notice }}</p>
      <p v-if="errorMsg" class="error-msg" role="alert">{{ errorMsg }}</p>
      <input
        v-model="form.title"
        class="title"
        :maxlength="MAX_TITLE_LENGTH"
        placeholder="제목을 입력해주세요"
        aria-label="제목"
      />
      <textarea
        v-model="form.content"
        class="content"
        :maxlength="MAX_CONTENT_LENGTH"
        placeholder="여행 이야기를 들려주세요"
        aria-label="내용"
      />

      <section class="block">
        <div v-if="hadImage" class="block-head">
          <h2>사진</h2>
          <EditActionTabs v-model="form.imageAction" label="사진" />
        </div>
        <div v-if="picksImage" class="photo-row">
          <button
            type="button"
            class="photo-pick"
            :class="{ filled: previewUrl || imageError }"
            :aria-label="previewUrl ? '다른 사진 고르기' : '사진 고르기'"
            @click="fileInput.click()"
          >
            <img v-if="previewUrl" :src="previewUrl" alt="고른 사진 미리보기" />
            <span v-else-if="imageError" class="file-name">{{ imageName }}</span>
            <template v-else><span class="plus" aria-hidden="true">+</span>사진 1장</template>
          </button>
          <input ref="fileInput" type="file" :accept="IMAGE_TYPES.join(',')" hidden @change="changeImage" />
          <p v-if="imageError" class="error-msg" role="alert">{{ imageError }}</p>
          <button v-else-if="previewUrl" type="button" class="text-button" @click="removeImage">사진 빼기</button>
          <p v-else class="hint">JPG, PNG · 5MB 이하<br />한 장만 올릴 수 있어요</p>
        </div>
        <img
          v-else-if="form.imageAction === 'KEEP'"
          :src="toImageUrl(original.imagePath)"
          alt="지금 사진"
          class="photo-now"
        />
        <p v-else class="hint">수정을 마치면 사진이 글에서 빠져요</p>
      </section>
    </div>

    <aside class="side">
      <div class="block-head">
        <h2>{{ hadTrip ? '첨부 여행' : '여행 일정 첨부' }} <span v-if="!hadTrip">(선택)</span></h2>
        <EditActionTabs v-if="hadTrip" v-model="form.tripAction" label="첨부 여행" />
      </div>

      <template v-if="picksTrip">
        <p v-if="tripsError" class="error-msg" role="alert">{{ tripsError }}</p>
        <TripPickList v-else-if="trips.length" v-model="form.tripId" :trips="trips" />
        <p v-else class="note">첨부할 여행이 아직 없어요</p>
      </template>
      <div v-else-if="form.tripAction === 'KEEP'" class="trip-now">
        <strong>{{ original.trip.title }}</strong>
        <span>{{ formatMonthDayDot(original.trip.capturedAt.slice(0, 10)) }} 저장 시점 일정</span>
      </div>
      <p v-else class="hint">수정을 마치면 일정이 글에서 빠져요</p>

      <p class="note">
        <template v-if="hadTrip">‘바꾸기’를 고르면 지금 시점의 일정으로 새로 저장돼요.</template>
        <template v-else>
          저장하는 시점의 일정이 그대로 공유돼요. 이후에 여행 일정을 고쳐도 이 글에는 반영되지 않아요.
        </template>
      </p>
    </aside>
  </form>
</template>

<style scoped>
.bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  height: 72px;
  padding: 0 40px;
  border-bottom: 1px solid var(--line);
}
.bar-left {
  display: flex;
  align-items: center;
  gap: 16px;
  font-size: 17px;
  font-weight: 700;
}
.close {
  border: none;
  background: none;
  font-size: 22px;
  color: var(--text-label);
  cursor: pointer;
}
.load-error {
  padding: 40px;
}
.editor {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 400px;
  gap: 48px;
  max-width: 1280px;
  min-height: calc(100vh - 72px);
  margin: 0 auto;
  padding: 40px 96px;
}
.main {
  display: flex;
  flex-direction: column;
  gap: 16px;
}
.title {
  flex: none;
  width: 100%;
  height: 60px;
  padding: 0;
  border: none;
  border-bottom: 2px solid var(--ink);
  font-size: 28px;
  font-weight: 800;
  letter-spacing: -0.04em;
  outline: none;
}
.title::placeholder,
.content::placeholder {
  color: var(--text-placeholder);
}
.content {
  flex: 1;
  min-height: 280px;
  padding: 18px;
  border: 2px solid transparent;
  border-radius: 16px;
  background: var(--surface-soft);
  font-size: 16px;
  line-height: 1.7;
  color: var(--text-strong);
  outline: none;
  resize: vertical;
}
.content:focus {
  border-color: var(--ink);
}
.block {
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.block-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
h2 {
  margin: 0;
  font-size: 15px;
  font-weight: 700;
}
h2 span {
  font-weight: 500;
  color: var(--text-sub);
}
.photo-row {
  display: flex;
  align-items: center;
  gap: 16px;
}
.photo-pick,
.photo-now {
  flex: none;
  width: 120px;
  height: 90px;
  border-radius: 14px;
}
.photo-pick {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 4px;
  padding: 0;
  overflow: hidden;
  border: 2px dashed var(--line-dashed);
  background: none;
  font-size: 13px;
  font-weight: 600;
  color: var(--text-label);
  cursor: pointer;
}
.photo-pick.filled {
  border: 2px solid var(--ink);
  background: var(--surface-soft);
}
.photo-pick img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}
.photo-now {
  background: var(--surface-soft);
  object-fit: cover;
}
.plus {
  font-size: 22px;
  line-height: 1;
}
.file-name {
  max-width: 100%;
  padding: 0 8px;
  overflow: hidden;
  font-size: 12px;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.hint {
  margin: 0;
  font-size: 13px;
  line-height: 1.6;
  color: var(--text-sub);
}
.text-button {
  padding: 8px 0;
  border: none;
  background: none;
  font-size: 13px;
  font-weight: 600;
  text-decoration: underline;
  cursor: pointer;
}
.side {
  display: flex;
  flex-direction: column;
  gap: 14px;
}
.trip-now {
  display: flex;
  flex-direction: column;
  padding: 14px 16px;
  border-radius: 16px;
  background: var(--surface-soft);
  font-size: 13px;
  color: var(--text-sub);
}
.trip-now strong {
  font-size: 15px;
  color: var(--ink);
  overflow-wrap: anywhere;
}
.note {
  margin: 0;
  padding: 14px 16px;
  border-radius: 16px;
  background: var(--surface-soft);
  font-size: 13px;
  line-height: 1.6;
  color: var(--text-label);
}
@media (max-width: 960px) {
  .bar {
    padding: 0 24px;
  }
  .editor {
    grid-template-columns: minmax(0, 1fr);
    padding: 32px 24px;
  }
}
</style>
