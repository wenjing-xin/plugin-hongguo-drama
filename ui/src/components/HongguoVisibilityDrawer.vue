<script setup lang="ts">
import { Toast, VAlert, VButton, VDrawer } from '@halo-dev/components'
import { computed, ref } from 'vue'
import {
  hongguoErrorMessage,
  updateHongguoVisibility,
  type HongguoDataVisibility,
} from '@/api/hongguo'
import HongguoVisibilityControls from './HongguoVisibilityControls.vue'

const props = defineProps<{ visibility: HongguoDataVisibility; canManage: boolean }>()
const emit = defineEmits<{ close: []; saved: [value: HongguoDataVisibility] }>()
const draft = ref({ ...props.visibility })
const saving = ref(false)
const error = ref('')
const dirty = computed(() =>
  (Object.keys(draft.value) as (keyof HongguoDataVisibility)[]).some(
    (key) => draft.value[key] !== props.visibility[key],
  ),
)

async function save() {
  if (!props.canManage || saving.value || !dirty.value) return
  saving.value = true
  error.value = ''
  try {
    const { snapshot } = await updateHongguoVisibility(draft.value)
    emit('saved', snapshot.account.visibility)
    Toast.success('公开范围已更新')
    emit('close')
  } catch (cause) {
    error.value = hongguoErrorMessage(cause, '公开范围保存失败，请重试')
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <VDrawer
    visible
    title="公开范围"
    placement="right"
    size="min(32rem, 100vw)"
    :before-close="() => !saving"
    @update:visible="emit('close')"
  >
    <div class="hg-page">
      <VAlert v-if="error" color="danger" :description="error" :closable="false" />
      <VAlert
        v-else
        color="info"
        description="开启的栏目可通过主题和公开 API 访问。"
        :closable="false"
      />
      <HongguoVisibilityControls v-model="draft" :disabled="!canManage || saving" />
    </div>
    <template #footer>
      <div class="hg-modal-actions">
        <VButton variant="outline" :disabled="saving" @click="emit('close')">{{
          canManage ? '取消' : '关闭'
        }}</VButton>
        <VButton v-if="canManage" color="primary" :loading="saving" :disabled="!dirty" @click="save"
          >保存公开范围</VButton
        >
      </div>
    </template>
  </VDrawer>
</template>
