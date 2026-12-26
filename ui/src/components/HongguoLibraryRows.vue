<script setup lang="ts">
import { VButton, VEmpty } from '@halo-dev/components'
import { computed } from 'vue'
import type {
  HongguoLibraryPage,
  HongguoRankingView,
  HongguoSeries,
  HongguoReview,
  HongguoProgress,
  LibraryMode,
  LibrarySection,
} from '@/types/hongguo'
import { canReviewSeries, formatDateTime } from '@/utils/hongguo'
import HongguoDramaCard from './HongguoDramaCard.vue'

const props = defineProps<{
  library: HongguoLibraryPage
  section: LibrarySection
  ranking?: HongguoRankingView
  mode: LibraryMode
  canManage: boolean
}>()
const emit = defineEmits<{
  review: [series: HongguoSeries]
  edit: [review: HongguoReview]
  remove: [review: HongguoReview]
  detail: [series: HongguoSeries]
}>()
interface Row {
  series: HongguoSeries
  detail: string
  progress?: HongguoProgress
  review?: HongguoReview
  upcoming?: boolean
  key?: string
}
const empty = {
  history: '暂无追剧记录',
  favorites: '暂无收藏的短剧',
  reservations: '暂无预约的短剧',
  reviews: '暂无短剧评价',
  rankings: '当前榜单暂无短剧',
}
const reviewed = computed(() => new Set(props.library.reviewedIds))
const rows = computed<Row[]>(() => {
  const data = props.library.snapshot
  switch (props.section) {
    case 'history':
      return data.history.map((progress) => ({
        series: progress.series,
        progress,
        detail: '最近观看 ' + formatDateTime(progress.updatedAt),
      }))
    case 'favorites':
      return data.favorites.map((item) => ({
        series: item.series,
        detail: '收藏于 ' + formatDateTime(item.collectedAt),
      }))
    case 'reservations':
      return [...data.reservationsOffline, ...data.reservationsOnline].map((item) => ({
        series: item.series,
        upcoming: !item.online,
        key: String(item.online) + '-' + (item.itemId || item.series.id),
        detail: item.online
          ? '已上线 ' + formatDateTime(item.publishAt)
          : '待上线 · ' + (item.publishText || formatDateTime(item.publishAt)),
      }))
    case 'reviews':
      return data.reviews.map((review) => ({
        review,
        series: {
          id: review.seriesId,
          title: review.title,
          coverUrl: review.coverUrl,
          description: '',
          badge: review.rating + ' / 5 星',
          tags: '',
        },
        detail: '更新于 ' + formatDateTime(review.updatedAt),
      }))
    case 'rankings':
      return (props.ranking?.items ?? []).map((item) => ({
        series: {
          id: item.seriesId,
          title: item.title,
          coverUrl: item.coverUrl,
          description: item.description,
          badge: item.episodeCount ? '全 ' + item.episodeCount + ' 集' : '',
          tags: '',
        },
        detail: [
          '第 ' + item.rank + ' 名',
          item.heat && '热度 ' + item.heat,
          item.score != null && '评分 ' + item.score,
        ]
          .filter(Boolean)
          .join(' · '),
      }))
    default:
      return []
  }
})
</script>
<template>
  <div v-if="rows.length" :class="mode === 'card' ? 'card-grid' : 'list-view'">
    <HongguoDramaCard
      v-for="row in rows"
      :key="row.key || row.series.id"
      :mode="mode"
      :series="row.series"
      :progress="row.progress"
      :review="row.review?.review"
      :detail="row.detail"
      @select="emit('detail', $event)"
    >
      <template v-if="canManage && !row.upcoming && canReviewSeries(row.series.id)" #actions>
        <template v-if="row.review">
          <VButton variant="outline" @click="emit('edit', row.review)">修改</VButton>
          <VButton color="danger" variant="ghost" @click="emit('remove', row.review)">删除</VButton>
        </template>
        <VButton v-else variant="outline" @click="emit('review', row.series)">{{
          reviewed.has(row.series.id) ? '修改评价' : '写评价'
        }}</VButton>
      </template>
    </HongguoDramaCard>
  </div>
  <VEmpty v-else :title="empty[section]" />
</template>
<style scoped>
@layer halo-plugins.plugin-hongguo-drama {
  .card-grid {
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(min(100%, 22rem), 1fr));
    gap: 1rem;
  }
  .list-view {
    min-width: 0;
  }
}
</style>
