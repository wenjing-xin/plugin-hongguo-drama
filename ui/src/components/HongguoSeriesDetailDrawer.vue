<script setup lang="ts">
import { VAlert, VDrawer, VLoading, VTag } from '@halo-dev/components'
import { computed, watch } from 'vue'
import RiMovie2Line from '~icons/ri/movie-2-line'
import { getHongguoSeriesDetail, hongguoErrorMessage } from '@/api/hongguo'
import type { HongguoSeries } from '@/types/hongguo'

const props = defineProps<{ visible: boolean; series: HongguoSeries | undefined }>()
const emit = defineEmits<{ close: [] }>()
const loading = defineModel<boolean>('loading', { default: false })
const detail = defineModel<HongguoSeries | undefined>('detail')
const error = defineModel<string>('error', { default: '' })
const title = computed(() => detail.value?.title || props.series?.title || '短剧详情')

async function load() {
  if (!props.visible || !props.series?.id) return
  loading.value = true
  error.value = ''
  detail.value = undefined
  try {
    detail.value = await getHongguoSeriesDetail(props.series.id)
  } catch (cause) {
    error.value = hongguoErrorMessage(cause, '短剧详情加载失败，请稍后重试')
  } finally {
    loading.value = false
  }
}
watch(() => [props.visible, props.series?.id], load, { immediate: true })
</script>

<template>
  <VDrawer
    :visible="visible"
    :title="title"
    placement="right"
    size="min(34rem, 100vw)"
    @update:visible="emit('close')"
  >
    <div class="hg-detail-drawer">
      <div class="hg-detail-cover">
        <img
          v-if="detail?.coverUrl || series?.coverUrl"
          :src="detail?.coverUrl || series?.coverUrl"
          :alt="title"
          referrerpolicy="no-referrer"
        />
        <RiMovie2Line v-else aria-label="暂无剧照" />
      </div>
      <VLoading v-if="loading" />
      <VAlert v-else-if="error" color="danger" :description="error" :closable="false" />
      <template v-else>
        <h2>{{ title }}</h2>
        <div class="hg-detail-facts">
          <VTag v-if="detail?.badge" rounded>{{ detail.badge }}</VTag>
          <span v-if="detail?.tags">{{ detail.tags }}</span>
        </div>
        <p>{{ detail?.description || '暂无剧情简介' }}</p>
        <div class="hg-detail-id">剧集编号：{{ series?.id }}</div>
      </template>
    </div>
  </VDrawer>
</template>

<style scoped>
@layer halo-plugins.plugin-hongguo-drama {
  .hg-detail-drawer {
    display: grid;
    gap: 1rem;
    color: var(--ui-color-foreground);
  }
  .hg-detail-cover {
    display: grid;
    place-items: center;
    width: min(100%, 14rem);
    aspect-ratio: 3 / 4;
    overflow: hidden;
    border-radius: var(--ui-radius-lg);
    background: var(--ui-color-surface-muted);
    color: var(--ui-color-foreground-secondary);
    font-size: 2rem;
  }
  .hg-detail-cover img {
    width: 100%;
    height: 100%;
    object-fit: cover;
  }
  .hg-detail-drawer h2 {
    margin: 0;
    font-size: 1.25rem;
  }
  .hg-detail-facts {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: 0.5rem;
    color: var(--ui-color-foreground-secondary);
  }
  .hg-detail-drawer p {
    margin: 0;
    font-size: 1rem;
    line-height: 1.7;
    white-space: pre-wrap;
  }
  .hg-detail-id {
    color: var(--ui-color-foreground-secondary);
    font-size: 0.875rem;
  }
}
</style>
