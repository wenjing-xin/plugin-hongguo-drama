import type {
  HongguoProgress,
  HongguoReview,
  HongguoSeries,
  HongguoSnapshotView,
} from '@/api/hongguo'

const DATE_TIME_FORMATTER = new Intl.DateTimeFormat('zh-CN', {
  year: 'numeric',
  month: '2-digit',
  day: '2-digit',
  hour: '2-digit',
  minute: '2-digit',
  hour12: false,
})

export function formatDateTime(value?: string | number | null) {
  if (value === null || value === undefined || value === '' || value === 0) {
    return '暂无'
  }
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) {
    return '暂无'
  }
  return DATE_TIME_FORMATTER.format(date)
}

export function formatDuration(value?: number | null) {
  if (!value || value <= 0) {
    return '00:00'
  }
  const totalSeconds = Math.floor(value / 1000)
  const hours = Math.floor(totalSeconds / 3600)
  const minutes = Math.floor((totalSeconds % 3600) / 60)
  const seconds = totalSeconds % 60
  const parts = [
    hours > 0 ? String(hours).padStart(2, '0') : null,
    String(minutes).padStart(2, '0'),
    String(seconds).padStart(2, '0'),
  ].filter(Boolean)
  return parts.join(':')
}

export function progressPercent(progress?: HongguoProgress | null) {
  if (!progress || progress.duration <= 0) {
    return 0
  }
  return Math.min(100, Math.max(0, Math.round((progress.position / progress.duration) * 100)))
}

export function canReviewSeries(seriesId?: string | null) {
  return Boolean(seriesId && /^[0-9]{1,30}$/.test(seriesId) && !/^0+$/.test(seriesId))
}

export function collectKnownSeries(snapshot?: HongguoSnapshotView | null) {
  const result = new Map<string, HongguoSeries>()
  const add = (series?: HongguoSeries | null) => {
    if (!series?.id || result.has(series.id)) {
      return
    }
    result.set(series.id, series)
  }
  snapshot?.history.forEach((item) => add(item.series))
  snapshot?.favorites.forEach((item) => add(item.series))
  snapshot?.reservationsOnline.forEach((item) => add(item.series))
  snapshot?.reservationsOffline.forEach((item) => add(item.series))
  snapshot?.reviews.forEach((review) => {
    if (!result.has(review.seriesId)) {
      result.set(review.seriesId, {
        id: review.seriesId,
        title: review.title,
        coverUrl: review.coverUrl,
        description: '',
        badge: '已评价',
        tags: '',
      })
    }
  })
  return [...result.values()]
}

export function reviewForSeries(reviews: HongguoReview[], seriesId?: string | null) {
  if (!seriesId) {
    return undefined
  }
  return reviews.find((item) => item.seriesId === seriesId)
}

export function splitTags(tags?: string | null) {
  if (!tags) {
    return []
  }
  return tags
    .split(/[·,，]/)
    .map((item) => item.trim())
    .filter(Boolean)
    .slice(0, 5)
}
