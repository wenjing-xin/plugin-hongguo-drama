<script setup lang="ts">
import { VTag } from '@halo-dev/components'
import { computed, ref, watch } from 'vue'
import RiMovie2Line from '~icons/ri/movie-2-line'
import type { HongguoProgress, HongguoSeries, LibraryMode } from '@/types/hongguo'
import { formatDuration, progressPercent, splitTags } from '@/utils/hongguo'

const emit = defineEmits<{ select: [series: HongguoSeries] }>()
const props = defineProps<{
  series: HongguoSeries
  mode: LibraryMode
  progress?: HongguoProgress
  detail?: string
  review?: string
}>()
const imageFailed = ref(false)
const title = computed(() =>
  !props.series.title || props.series.title === '剧集 ' + props.series.id
    ? '暂无剧名'
    : props.series.title,
)
const tags = computed(() => splitTags(props.series.tags).slice(0, 2))
const percent = computed(() => progressPercent(props.progress))
function selectCard(event: MouseEvent) {
  const target = event.target as HTMLElement
  if (target.closest('button, a, input, textarea, select')) return
  emit('select', props.series)
}
watch(
  () => props.series.coverUrl,
  () => {
    imageFailed.value = false
  },
)
</script>

<template>
  <article
    class="drama"
    :class="{ 'drama-list': mode === 'list' }"
    role="button"
    tabindex="0"
    @click="selectCard"
    @keydown.enter="emit('select', series)"
  >
    <div class="cover">
      <img
        v-if="series.coverUrl && !imageFailed"
        :src="series.coverUrl"
        :alt="title"
        loading="lazy"
        referrerpolicy="no-referrer"
        @error="imageFailed = true"
      />
      <RiMovie2Line v-else aria-label="暂无封面" />
    </div>
    <div class="info">
      <h3 :title="title">{{ title }}</h3>
      <div v-if="series.badge || tags.length" class="facts">
        <VTag v-if="series.badge" rounded>{{ series.badge }}</VTag>
        <span v-if="tags.length">{{ tags.join(' · ') }}</span>
      </div>
      <p v-if="review !== undefined" class="review">{{ review || '暂未填写评价内容' }}</p>
      <p v-else-if="!progress && series.description" class="intro" :title="series.description">
        {{ series.description }}
      </p>
      <div v-if="progress" class="progress">
        <div class="watch">
          <span>看到第 {{ progress.episodeIndex + 1 }} 集</span>
          <span v-if="progress.duration > 0"
            >{{ formatDuration(progress.position) }} / {{ formatDuration(progress.duration) }}</span
          >
        </div>
        <progress
          v-if="progress.duration > 0"
          :value="percent"
          max="100"
          :aria-label="'本集进度 ' + percent + '%'"
        />
      </div>
      <p v-if="detail" class="detail">{{ detail }}</p>
    </div>
    <div v-if="$slots.actions" class="actions"><slot name="actions" /></div>
  </article>
</template>

<style scoped>
@layer halo-plugins.plugin-hongguo-drama {
  .drama {
    display: grid;
    grid-template-columns: minmax(5.5rem, 30%) minmax(0, 1fr);
    grid-template-rows: 1fr auto;
    align-items: start;
    gap: 0.75rem 1rem;
    padding: 1rem;
    font-size: 0.875rem;
    line-height: 1.5;
    color: var(--ui-color-foreground);
    cursor: pointer;
    border: 1px solid var(--ui-color-border);
    border-radius: var(--ui-radius-lg);
    background: var(--ui-color-surface);
    container-type: inline-size;
  }
  .cover {
    grid-row: 1 / -1;
    display: grid;
    place-items: center;
    width: 100%;
    aspect-ratio: 3/4;
    border-radius: var(--ui-radius-md);
    overflow: hidden;
    background: var(--ui-color-surface-muted);
    color: var(--ui-color-foreground-secondary);
    font-size: 1.75rem;
  }
  .cover img {
    width: 100%;
    height: 100%;
    object-fit: cover;
    min-height: 0;
  }
  .info {
    display: grid;
    gap: 0.45rem;
    min-width: 0;
    overflow-wrap: anywhere;
  }
  h3,
  .intro {
    display: -webkit-box;
    -webkit-box-orient: vertical;
    -webkit-line-clamp: 2;
    overflow: hidden;
  }
  h3 {
    font-size: 1rem;
    line-height: 1.4;
    font-weight: 600;
  }
  .intro,
  .detail,
  .facts,
  .watch {
    color: var(--ui-color-foreground-secondary);
  }
  .facts,
  .actions,
  .watch {
    display: flex;
    align-items: center;
    gap: 0.5rem;
    flex-wrap: wrap;
  }
  .facts span {
    white-space: nowrap;
    text-overflow: ellipsis;
    overflow: hidden;
  }
  .actions {
    grid-column: 2;
    align-self: end;
  }
  .watch {
    justify-content: space-between;
    font-variant-numeric: tabular-nums;
    gap: 0.125rem 0.5rem;
  }
  .progress {
    display: grid;
    gap: 0.375rem;
  }
  progress {
    width: 100%;
    height: 0.3rem;
    overflow: hidden;
    appearance: none;
    border: 0;
    border-radius: 1rem;
    background: var(--ui-color-surface-muted);
    accent-color: var(--ui-color-primary);
  }
  progress::-webkit-progress-bar {
    background: var(--ui-color-surface-muted);
  }
  progress::-webkit-progress-value {
    background: var(--ui-color-primary);
    border-radius: inherit;
  }
  .review {
    white-space: pre-wrap;
  }
  .drama-list {
    grid-template-columns: 4.5rem minmax(0, 1fr) auto;
    grid-template-rows: auto;
    align-items: center;
    padding: 1rem 0;
    border: 0;
    border-bottom: 1px solid var(--ui-color-border);
    border-radius: 0;
  }
  .drama-list:last-child {
    border-bottom: 0;
  }
  .drama-list .actions {
    grid-column: 3;
    align-self: center;
  }
  .drama-list .progress {
    max-width: 24rem;
  }
  @container (min-width: 46rem) {
    .info {
      grid-template-columns: minmax(0, 1fr) minmax(15rem, 35%);
      gap: 0.5rem 2rem;
      align-items: center;
    }
    h3,
    .facts {
      grid-column: 1;
    }
    .intro,
    .progress,
    .review {
      grid-column: 2;
      grid-row: 1;
    }
    .detail {
      grid-column: 2;
      grid-row: 2;
    }
  }
  @media (max-width: 640px) {
    .drama {
      padding: 0.75rem;
      gap: 0.625rem 0.75rem;
      grid-template-columns: 4.75rem minmax(0, 1fr);
    }
    .drama-list {
      padding-inline: 0;
      grid-template-rows: 1fr auto;
      align-items: start;
    }
    .drama-list .actions {
      grid-column: 2;
    }
  }
}
</style>
