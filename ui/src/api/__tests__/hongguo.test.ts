import { beforeEach, describe, expect, it, vi } from 'vitest'

type ApiMock = (params?: unknown) => Promise<{ data: { ok: boolean } }>

const generatedApi = vi.hoisted(() => ({
  deleteHongguoReview: vi.fn<ApiMock>(),
  disconnectHongguoAccount: vi.fn<ApiMock>(),
  getHongguoAccount: vi.fn<ApiMock>(),
  getHongguoRankings: vi.fn<ApiMock>(),
  pollHongguoQrLogin: vi.fn<ApiMock>(),
  startHongguoQrLogin: vi.fn<ApiMock>(),
  syncHongguoAccount: vi.fn<ApiMock>(),
  updateHongguoVisibility: vi.fn<ApiMock>(),
  upsertHongguoReview: vi.fn<ApiMock>(),
}))

vi.mock('@/api/generated', () => ({
  ConsoleApiHongguoWebjingComV1alpha1HongguoDramaConsoleApi: class {
    deleteHongguoReview = generatedApi.deleteHongguoReview
    disconnectHongguoAccount = generatedApi.disconnectHongguoAccount
    getHongguoAccount = generatedApi.getHongguoAccount
    getHongguoRankings = generatedApi.getHongguoRankings
    pollHongguoQrLogin = generatedApi.pollHongguoQrLogin
    startHongguoQrLogin = generatedApi.startHongguoQrLogin
    syncHongguoAccount = generatedApi.syncHongguoAccount
    updateHongguoVisibility = generatedApi.updateHongguoVisibility
    upsertHongguoReview = generatedApi.upsertHongguoReview
  },
}))

import {
  deleteHongguoReview,
  disconnectHongguoAccount,
  getHongguoRankings,
  getHongguoSnapshot,
  pollHongguoQrLogin,
  startHongguoQrLogin,
  syncHongguoAccount,
  updateHongguoVisibility,
  upsertHongguoReview,
} from '@/api/hongguo'
import type { HongguoDataVisibility, HongguoReviewRequest } from '@/types/hongguo'

const response = { data: { ok: true } }

describe('hongguo single-account API facade', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    Object.values(generatedApi).forEach((mock) => mock.mockResolvedValue(response))
  })

  it('reads the site account through the generated console client', async () => {
    await expect(getHongguoSnapshot()).resolves.toEqual(response.data)
    expect(generatedApi.getHongguoAccount).toHaveBeenCalledOnce()
  })

  it('passes generated request parameter objects for query and body operations', async () => {
    const visibility: HongguoDataVisibility = {
      profile: true,
      history: false,
      favorites: true,
      reservations: false,
      reviews: true,
    }
    const review: HongguoReviewRequest = {
      seriesId: '7123456789012345678',
      title: '测试短剧',
      coverUrl: '',
      rating: 5,
      review: '很好看',
    }

    await startHongguoQrLogin()
    await pollHongguoQrLogin('attempt-1')
    await getHongguoRankings('comic', 3)
    await updateHongguoVisibility(visibility)
    await upsertHongguoReview(review)
    await deleteHongguoReview(review.seriesId)

    expect(generatedApi.startHongguoQrLogin).toHaveBeenCalledOnce()
    expect(generatedApi.pollHongguoQrLogin).toHaveBeenCalledWith({ attemptId: 'attempt-1' })
    expect(generatedApi.getHongguoRankings).toHaveBeenCalledWith({ board: 'comic', page: 3 })
    expect(generatedApi.updateHongguoVisibility).toHaveBeenCalledWith({
      hongguoDataVisibility: visibility,
    })
    expect(generatedApi.upsertHongguoReview).toHaveBeenCalledWith({
      hongguoReviewRequest: review,
    })
    expect(generatedApi.deleteHongguoReview).toHaveBeenCalledWith({
      seriesId: review.seriesId,
    })
  })

  it('syncs and disconnects the single site account without resource identifiers', async () => {
    await syncHongguoAccount()
    await disconnectHongguoAccount()

    expect(generatedApi.syncHongguoAccount).toHaveBeenCalledWith()
    expect(generatedApi.disconnectHongguoAccount).toHaveBeenCalledWith()
  })
})
