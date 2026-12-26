<script setup lang="ts">
import { VEntity, VEntityContainer, VEntityField, VSwitch } from '@halo-dev/components'
import type { HongguoDataVisibility } from '@/api/hongguo'

const props = withDefaults(
  defineProps<{
    modelValue: HongguoDataVisibility
    disabled?: boolean
  }>(),
  {
    disabled: false,
  },
)

const emit = defineEmits<{
  'update:modelValue': [value: HongguoDataVisibility]
}>()

const options: Array<{
  key: keyof HongguoDataVisibility
  label: string
  description: string
}> = [
  {
    key: 'profile',
    label: '公开个人资料',
    description: '公开红果昵称和头像，不公开 Halo 用户名及账号凭据。',
  },
  {
    key: 'history',
    label: '公开追剧进度',
    description: '主题端和公开 API 可读取正在追的短剧与观看进度。',
  },
  {
    key: 'favorites',
    label: '公开收藏',
    description: '主题端和公开 API 可读取收藏的短剧列表。',
  },
  {
    key: 'reservations',
    label: '公开预约',
    description: '主题端和公开 API 可读取已上线和待上线的预约短剧。',
  },
  {
    key: 'reviews',
    label: '公开评价',
    description: '主题端和公开 API 可读取你在 Halo 中录入的短剧评价。',
  },
]

function update(key: keyof HongguoDataVisibility, value: boolean) {
  emit('update:modelValue', {
    ...props.modelValue,
    [key]: value,
  })
}
</script>

<template>
  <VEntityContainer>
    <VEntity v-for="option in options" :key="option.key">
      <template #start>
        <VEntityField :title="option.label">
          <template #description
            ><span class="hg-muted">{{ option.description }}</span></template
          >
        </VEntityField>
      </template>
      <template #end>
        <VSwitch
          :model-value="modelValue[option.key]"
          :disabled="disabled"
          :aria-label="option.label"
          @update:model-value="update(option.key, $event)"
        />
      </template>
    </VEntity>
  </VEntityContainer>
</template>
