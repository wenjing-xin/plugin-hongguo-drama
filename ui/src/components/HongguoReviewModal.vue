<script setup lang="ts">
import { VAlert, VButton, VModal, VSegmentedControl } from '@halo-dev/components'
import { computed, ref, watch } from 'vue'
import type { HongguoReview, HongguoReviewRequest, HongguoSeries } from '@/api/hongguo'
import { canReviewSeries } from '@/utils/hongguo'

const props = withDefaults(
  defineProps<{
    visible: boolean
    seriesOptions: HongguoSeries[]
    review?: HongguoReview
    initialSeries?: HongguoSeries
    submitting?: boolean
  }>(),
  {
    review: undefined,
    initialSeries: undefined,
    submitting: false,
  },
)

const emit = defineEmits<{
  'update:visible': [value: boolean]
  submit: [payload: HongguoReviewRequest]
}>()

const MANUAL_ID = '__manual__'
const selectedId = ref('')
const seriesId = ref('')
const title = ref('')
const coverUrl = ref('')
const rating = ref(5)
const reviewText = ref('')
const validationMessage = ref('')
const ratingOptions = [1, 2, 3, 4, 5].map((value) => ({
  value,
  label: `${value} 星`,
}))

const options = computed(() => {
  const values = props.seriesOptions.filter((item) => canReviewSeries(item.id))
  const initial = props.initialSeries
  if (initial && canReviewSeries(initial.id)) {
    return [initial, ...values.filter((item) => item.id !== initial.id)]
  }
  return values
})
const seriesSelectOptions = computed(() => [
  ...options.value.map((item) => ({
    label: `${item.title}（${item.id}）`,
    value: item.id,
  })),
  { label: '手动填写其他短剧', value: MANUAL_ID },
])

const isEditing = computed(() => Boolean(props.review))
const isManual = computed(() => !isEditing.value && selectedId.value === MANUAL_ID)

watch(
  () => props.visible,
  (visible) => {
    if (!visible) {
      return
    }
    validationMessage.value = ''
    if (props.review) {
      selectedId.value = props.review.seriesId
      seriesId.value = props.review.seriesId
      title.value = props.review.title
      coverUrl.value = props.review.coverUrl
      rating.value = Math.min(5, Math.max(1, props.review.rating || 5))
      reviewText.value = props.review.review
      return
    }

    const preferred =
      props.initialSeries && canReviewSeries(props.initialSeries.id)
        ? props.initialSeries
        : options.value[0]
    if (preferred) {
      selectedId.value = preferred.id
      seriesId.value = preferred.id
      title.value = preferred.title
      coverUrl.value = preferred.coverUrl
    } else {
      selectedId.value = MANUAL_ID
      seriesId.value = ''
      title.value = ''
      coverUrl.value = ''
    }
    rating.value = 5
    reviewText.value = ''
  },
)

watch(selectedId, (value) => {
  if (isEditing.value || value === MANUAL_ID) {
    if (value === MANUAL_ID) {
      seriesId.value = ''
      title.value = ''
      coverUrl.value = ''
    }
    return
  }
  const selected = options.value.find((item) => item.id === value)
  if (!selected) {
    return
  }
  seriesId.value = selected.id
  title.value = selected.title
  coverUrl.value = selected.coverUrl
})

function close() {
  if (!props.submitting) {
    emit('update:visible', false)
  }
}

function submit() {
  validationMessage.value = ''
  if (!canReviewSeries(seriesId.value)) {
    validationMessage.value = '请选择有效短剧，或填写正确的数字剧集编号'
    return
  }
  if (!title.value.trim()) {
    validationMessage.value = '请填写短剧名称'
    return
  }
  if (rating.value < 1 || rating.value > 5) {
    validationMessage.value = '请选择 1 到 5 星评分'
    return
  }
  emit('submit', {
    seriesId: seriesId.value.trim(),
    title: title.value.trim(),
    coverUrl: coverUrl.value.trim(),
    rating: rating.value,
    review: reviewText.value.trim(),
  })
}
</script>

<template>
  <VModal
    :visible="visible"
    :title="isEditing ? '修改短剧评价' : '录入短剧评价'"
    :width="640"
    mount-to-body
    :before-close="() => !submitting"
    @update:visible="emit('update:visible', $event)"
  >
    <form id="hongguo-review-form" class="review-form" @submit.prevent="submit">
      <FormKit
        v-if="!isEditing"
        v-model="selectedId"
        type="select"
        name="selectedSeries"
        label="选择短剧"
        :options="seriesSelectOptions"
        :outer-class="['!mb-0']"
      />

      <template v-if="isManual">
        <FormKit
          v-model="seriesId"
          type="text"
          name="seriesId"
          label="短剧编号"
          inputmode="numeric"
          maxlength="30"
          placeholder="例如：7123456789012345678"
          :outer-class="['!mb-0']"
        />
        <FormKit
          v-model="title"
          type="text"
          name="title"
          label="短剧名称"
          maxlength="120"
          :outer-class="['!mb-0']"
        />
        <FormKit
          v-model="coverUrl"
          type="text"
          name="coverUrl"
          label="封面地址"
          maxlength="2048"
          placeholder="可留空，仅支持 HTTPS 地址"
          :outer-class="['!mb-0']"
        />
      </template>

      <div class="review-form__selected" v-else>
        <strong>{{ title || '未选择短剧' }}</strong>
        <span>剧集编号：{{ seriesId }}</span>
      </div>

      <div class="hg-form-field">
        <span>评分</span>
        <VSegmentedControl v-model="rating" :options="ratingOptions" aria-label="评分" block />
      </div>

      <FormKit
        v-model="reviewText"
        type="textarea"
        name="review"
        label="评价内容"
        maxlength="2000"
        placeholder="记录你的观剧感受、推荐理由或剧情评价"
        auto-height
        :max-auto-height="240"
        :outer-class="['!mb-0']"
      />

      <VAlert
        v-if="validationMessage"
        color="danger"
        variant="soft"
        :closable="false"
        :description="validationMessage"
      />
    </form>
    <template #footer>
      <div class="hg-modal-actions">
        <VButton color="secondary" variant="outline" :disabled="submitting" @click="close">
          取消
        </VButton>
        <VButton
          color="primary"
          variant="solid"
          form="hongguo-review-form"
          native-type="submit"
          :loading="submitting"
        >
          保存评价
        </VButton>
      </div>
    </template>
  </VModal>
</template>

<style scoped>
@layer halo-plugins.plugin-hongguo-drama {
  .review-form {
    display: flex;
    flex-direction: column;
    gap: 1rem;
  }

  .review-form__selected {
    display: flex;
    flex-direction: column;
    gap: 0.25rem;
    border: 1px solid var(--ui-color-border);
    border-radius: var(--ui-radius-md);
    background: var(--ui-color-surface-muted);
    padding: 0.75rem 0.875rem;
  }

  .review-form__selected strong {
    font-size: 1rem;
  }

  .review-form__selected span {
    color: var(--ui-color-foreground-secondary);
    font-size: 0.875rem;
  }
}
</style>
