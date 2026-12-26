import { axiosInstance } from '@halo-dev/api-client'
import { ConsoleApiHongguoWebjingComV1alpha1HongguoDramaConsoleApi } from '@/api/generated'
import type {
  HongguoDataVisibility,
  HongguoLibraryPage,
  LibrarySection,
  HongguoQrPoll,
  HongguoQrStart,
  HongguoRankingBoard,
  HongguoRankingView,
  HongguoReviewRequest,
  HongguoSnapshotView,
  HongguoSeries,
  HongguoSyncResult,
} from '@/types/hongguo'

export type {
  HongguoAccountView,
  HongguoDataVisibility,
  HongguoFavorite,
  HongguoProgress,
  HongguoLibraryPage,
  LibrarySection,
  HongguoQrPoll,
  HongguoQrStart,
  HongguoRankingBoard,
  HongguoRankingItem,
  HongguoRankingView,
  HongguoReservation,
  HongguoReview,
  HongguoReviewRequest,
  HongguoSeries,
  HongguoSnapshotView,
  HongguoSyncResult,
} from '@/types/hongguo'

const consoleApi = new ConsoleApiHongguoWebjingComV1alpha1HongguoDramaConsoleApi(
  undefined,
  '',
  axiosInstance,
)

export function emptyVisibility(): HongguoDataVisibility {
  return {
    profile: false,
    history: false,
    favorites: false,
    reservations: false,
    reviews: false,
  }
}

export async function getHongguoLibrary(section: LibrarySection, page: number, size: number) {
  const { data } = await consoleApi.listHongguoLibrary({ section, page, size })
  return data as HongguoLibraryPage
}

export async function getHongguoSeriesDetail(seriesId: string) {
  const { data } = await axiosInstance.get(
    '/apis/console.api.hongguo.webjing.com/v1alpha1/hongguo-account/series?seriesId=' +
      encodeURIComponent(seriesId),
  )
  return data as HongguoSeries
}

export async function getHongguoSnapshot(): Promise<HongguoSnapshotView> {
  const { data } = await consoleApi.getHongguoAccount()
  return data as HongguoSnapshotView
}

export async function startHongguoQrLogin(): Promise<HongguoQrStart> {
  const { data } = await consoleApi.startHongguoQrLogin()
  return data as HongguoQrStart
}

export async function pollHongguoQrLogin(attemptId: string): Promise<HongguoQrPoll> {
  const { data } = await consoleApi.pollHongguoQrLogin({ attemptId })
  return data as HongguoQrPoll
}

export async function syncHongguoAccount(): Promise<HongguoSyncResult> {
  const { data } = await consoleApi.syncHongguoAccount()
  return data as HongguoSyncResult
}

export async function updateHongguoVisibility(
  visibility: HongguoDataVisibility,
): Promise<HongguoSyncResult> {
  const { data } = await consoleApi.updateHongguoVisibility({
    hongguoDataVisibility: visibility,
  })
  return data as HongguoSyncResult
}

export async function disconnectHongguoAccount() {
  await consoleApi.disconnectHongguoAccount()
}

export async function getHongguoRankings(
  board: HongguoRankingBoard,
  page: number,
): Promise<HongguoRankingView> {
  const { data } = await consoleApi.getHongguoRankings({ board, page })
  return data as HongguoRankingView
}

export async function upsertHongguoReview(
  payload: HongguoReviewRequest,
): Promise<HongguoSyncResult> {
  const { data } = await consoleApi.upsertHongguoReview({
    hongguoReviewRequest: payload,
  })
  return data as HongguoSyncResult
}

export async function deleteHongguoReview(seriesId: string): Promise<HongguoSyncResult> {
  const { data } = await consoleApi.deleteHongguoReview({ seriesId })
  return data as HongguoSyncResult
}

export function hongguoErrorMessage(error: unknown, fallback: string) {
  if (typeof error === 'object' && error !== null) {
    const candidate = error as {
      response?: { data?: unknown }
      message?: unknown
    }
    const data = candidate.response?.data
    if (typeof data === 'string' && data.trim()) {
      return data.trim()
    }
    if (typeof data === 'object' && data !== null) {
      const problem = data as Record<string, unknown>
      for (const key of ['detail', 'message', 'title', 'error']) {
        const value = problem[key]
        if (typeof value === 'string' && value.trim()) {
          return value.trim()
        }
      }
    }
    if (typeof candidate.message === 'string' && candidate.message.trim()) {
      return candidate.message.trim()
    }
  }
  return fallback
}
