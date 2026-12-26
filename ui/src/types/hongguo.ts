import type {
  HongguoAccountView as GeneratedHongguoAccountView,
  HongguoDataVisibility as GeneratedHongguoDataVisibility,
  HongguoFavorite as GeneratedHongguoFavorite,
  HongguoLibraryPage as GeneratedHongguoLibraryPage,
  HongguoProgress as GeneratedHongguoProgress,
  HongguoQrPoll as GeneratedHongguoQrPoll,
  HongguoQrStart as GeneratedHongguoQrStart,
  HongguoRankingItem as GeneratedHongguoRankingItem,
  HongguoRankingView as GeneratedHongguoRankingView,
  HongguoReservation as GeneratedHongguoReservation,
  HongguoReview as GeneratedHongguoReview,
  HongguoReviewRequest as GeneratedHongguoReviewRequest,
  HongguoSyncResult as GeneratedHongguoSyncResult,
  HongguoSeries as GeneratedHongguoSeries,
  HongguoSnapshotView as GeneratedHongguoSnapshotView,
} from '@/api/generated'

/**
 * OpenAPI marks response fields as optional because the backend DTOs do not carry
 * Bean Validation annotations. Successful responses always include these properties.
 */
type ApiRequired<T> =
  T extends Array<infer Item>
    ? Array<ApiRequired<NonNullable<Item>>>
    : T extends object
      ? { [Key in keyof T]-?: ApiRequired<NonNullable<T[Key]>> }
      : NonNullable<T>

type NullableProperties<T, Key extends keyof T> = Omit<T, Key> & {
  [Property in Key]: T[Property] | null
}

export type HongguoRankingBoard = 'all' | 'real' | 'comic' | 'ai'

export type HongguoDataVisibility = ApiRequired<GeneratedHongguoDataVisibility>

export type HongguoAccountView = ApiRequired<GeneratedHongguoAccountView>

export type HongguoSeries = ApiRequired<GeneratedHongguoSeries>

export type HongguoProgress = ApiRequired<GeneratedHongguoProgress>

export type HongguoFavorite = ApiRequired<GeneratedHongguoFavorite>

export type HongguoReview = ApiRequired<GeneratedHongguoReview>

export type HongguoReviewRequest = ApiRequired<GeneratedHongguoReviewRequest>

type RequiredReservation = ApiRequired<GeneratedHongguoReservation>

export type HongguoReservation = NullableProperties<RequiredReservation, 'itemType'>

type RequiredSnapshot = ApiRequired<GeneratedHongguoSnapshotView>

export type HongguoSnapshotView = Omit<
  RequiredSnapshot,
  'account' | 'favorites' | 'history' | 'reservationsOffline' | 'reservationsOnline' | 'reviews'
> & {
  account: HongguoAccountView
  favorites: HongguoFavorite[]
  history: HongguoProgress[]
  reservationsOffline: HongguoReservation[]
  reservationsOnline: HongguoReservation[]
  reviews: HongguoReview[]
}

export type LibrarySection = 'history' | 'favorites' | 'reservations' | 'reviews' | 'rankings'
export type LibraryMode = 'card' | 'list'
export type HongguoLibraryPage = Omit<ApiRequired<GeneratedHongguoLibraryPage>, 'snapshot'> & {
  snapshot: HongguoSnapshotView
}

type RequiredSyncResult = ApiRequired<GeneratedHongguoSyncResult>

export type HongguoSyncResult = Omit<RequiredSyncResult, 'snapshot'> & {
  snapshot: HongguoSnapshotView
}

export type HongguoQrStart = ApiRequired<GeneratedHongguoQrStart>

type RequiredQrPoll = Omit<ApiRequired<GeneratedHongguoQrPoll>, 'status'> & {
  status: 'PENDING' | 'SCANNED' | 'CONFIRMED' | 'EXPIRED'
}

export type HongguoQrPoll = NullableProperties<RequiredQrPoll, 'account'>

type RequiredRankingItem = ApiRequired<GeneratedHongguoRankingItem>

export type HongguoRankingItem = NullableProperties<RequiredRankingItem, 'score'>

type RequiredRankingView = ApiRequired<GeneratedHongguoRankingView>

export type HongguoRankingView = Omit<RequiredRankingView, 'board' | 'items'> & {
  board: HongguoRankingBoard
  items: HongguoRankingItem[]
}
