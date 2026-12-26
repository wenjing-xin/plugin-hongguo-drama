<script setup lang="ts">
import {
  Dialog,
  Toast,
  VAlert,
  VAvatar,
  VButton,
  VCard,
  VPagination,
  VLoading,
  VPageHeader,
  VPageShell,
  VSegmentedControl,
  VTabItem,
  VTabs,
  VTag,
} from '@halo-dev/components'
import { utils } from '@halo-dev/ui-shared'
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import RiLayoutGridLine from '~icons/ri/layout-grid-line'
import RiListUnordered from '~icons/ri/list-unordered'
import RiSettings3Line from '~icons/ri/settings-3-line'
import RiExternalLinkLine from '~icons/ri/external-link-line'
import RiFilmLine from '~icons/ri/film-line'
import RiMovie2Line from '~icons/ri/movie-2-line'
import RiQrScan2Line from '~icons/ri/qr-scan-2-line'
import RiRefreshLine from '~icons/ri/refresh-line'
import RiStarLine from '~icons/ri/star-line'
import {
  deleteHongguoReview,
  disconnectHongguoAccount,
  getHongguoLibrary,
  getHongguoRankings,
  getHongguoSnapshot,
  hongguoErrorMessage,
  syncHongguoAccount,
  upsertHongguoReview,
  type HongguoDataVisibility,
  type HongguoLibraryPage,
  type LibrarySection,
  type HongguoRankingBoard,
  type HongguoRankingView,
  type HongguoReview,
  type HongguoReviewRequest,
  type HongguoSeries,
} from '@/api/hongguo'
import HongguoLibraryRows from '@/components/HongguoLibraryRows.vue'
import HongguoLoginModal from '@/components/HongguoLoginModal.vue'
import HongguoReviewModal from '@/components/HongguoReviewModal.vue'
import HongguoSeriesDetailDrawer from '@/components/HongguoSeriesDetailDrawer.vue'
import HongguoVisibilityDrawer from '@/components/HongguoVisibilityDrawer.vue'
import { collectKnownSeries, formatDateTime, reviewForSeries } from '@/utils/hongguo'

const route = useRoute()
const router = useRouter()
const library = ref<HongguoLibraryPage>()
const snapshot = computed(() => library.value?.snapshot)
const loading = ref(true)
const refreshing = ref(false)
const syncing = ref(false)
const settingsVisible = ref(false)
const detailVisible = ref(false)
const detailSeries = ref<HongguoSeries>()
const detailLoading = ref(false)
const detailData = ref<HongguoSeries>()
const detailError = ref('')
const disconnecting = ref(false)
const errorMessage = ref('')
const loadFailed = ref(false)
const sizes = [12, 24, 48]
const modes = [
  { value: 'card', label: '卡片', icon: RiLayoutGridLine },
  { value: 'list', label: '列表', icon: RiListUnordered },
] as const
const mode = computed(() => (route.query.view === 'list' ? 'list' : 'card'))
const tabs = computed(
  () =>
    [
      { id: 'history', label: '追剧', badge: String(library.value?.historyCount ?? 0) },
      { id: 'favorites', label: '收藏', badge: String(library.value?.favoritesCount ?? 0) },
      { id: 'reservations', label: '预约', badge: String(library.value?.reservationsCount ?? 0) },
      { id: 'reviews', label: '评价', badge: String(library.value?.reviewsCount ?? 0) },
      { id: 'rankings', label: '红果热榜', badge: '' },
    ] as const,
)
const activeTab = computed<LibrarySection>(
  () => tabs.value.find((tab) => tab.id === route.query.tab)?.id ?? 'history',
)
const page = computed(() => {
  const value = Number(route.query.page)
  return Number.isInteger(value) &&
    value > 0 &&
    value <= (activeTab.value === 'rankings' ? 100 : 2147483647)
    ? value
    : 1
})
const size = computed(() => sizes.find((x) => x === Number(route.query.size)) ?? 12)
function navigate(changes: Record<string, string | number>) {
  return router.replace({ query: { ...route.query, ...changes } })
}
function paginate(next: { page: number; size: number }) {
  navigate({ page: next.size === size.value ? next.page : 1, size: next.size })
}

const qrVisible = ref(false)
const canManage = utils.permission.has(['plugin:hongguo-drama:manage'])

const reviewModalVisible = ref(false)
const reviewSubmitting = ref(false)
const editingReview = ref<HongguoReview>()
const reviewInitialSeries = ref<HongguoSeries>()

const ranking = ref<HongguoRankingView>()
const rankingBoard = computed(
  () => rankingBoards.find((board) => board.value === route.query.board)?.value ?? 'all',
)
const rankingBoards: Array<{ value: HongguoRankingBoard; label: string }> = [
  { value: 'all', label: '综合榜' },
  { value: 'real', label: '真人剧' },
  { value: 'comic', label: '漫剧' },
  { value: 'ai', label: 'AI 剧' },
]

const account = computed(() => snapshot.value?.account)
const connected = computed(() => account.value?.connected ?? false)
const knownSeries = ref<HongguoSeries[]>([])
function openDetail(series: HongguoSeries) {
  detailSeries.value = series
  detailVisible.value = true
}
function closeDetail() {
  detailVisible.value = false
}

function onSaved(value: HongguoDataVisibility) {
  if (account.value) account.value.visibility = value
}
let requestId = 0
async function loadSnapshot(options: { silent?: boolean } = {}) {
  const id = ++requestId
  const section = activeTab.value
  loading.value = !options.silent
  refreshing.value = !!options.silent
  errorMessage.value = ''
  loadFailed.value = false
  try {
    const result = await getHongguoLibrary(section, page.value, size.value)
    if (id !== requestId) return
    library.value = result
    if (section === 'rankings' && result.snapshot.account.connected) {
      const board = await getHongguoRankings(rankingBoard.value, page.value)
      if (id !== requestId) return
      ranking.value = board
    } else if (section !== 'rankings' && result.page !== page.value) {
      await navigate({ page: result.page })
    }
  } catch (error) {
    if (id !== requestId) return
    loadFailed.value = true
    errorMessage.value = hongguoErrorMessage(error, '红果数据加载失败，请稍后重试')
  } finally {
    if (id === requestId) {
      loading.value = false
      refreshing.value = false
    }
  }
}

async function syncNow() {
  if (syncing.value) {
    return
  }
  syncing.value = true
  errorMessage.value = ''
  try {
    const result = await syncHongguoAccount()
    await loadSnapshot({ silent: true })
    if (result.warnings.length) {
      Toast.warning(`同步完成，部分栏目沿用上次数据：${result.warnings.join('；')}`)
    } else {
      Toast.success('红果账号数据已同步')
    }
  } catch (error) {
    const message = hongguoErrorMessage(error, '红果账号同步失败，请稍后重试')
    errorMessage.value = message
    Toast.error(message)
  } finally {
    syncing.value = false
  }
}

function confirmDisconnect() {
  Dialog.warning({
    title: '断开红果账号',
    description: '将删除本站绑定的红果凭据、同步快照和本地评价，此操作无法撤销。',
    confirmType: 'danger',
    confirmText: '断开并删除',
    cancelText: '取消',
    onConfirm: async () => {
      disconnecting.value = true
      errorMessage.value = ''
      try {
        await disconnectHongguoAccount()
        settingsVisible.value = false
        await loadSnapshot()
        Toast.success('红果账号已断开')
      } catch (error) {
        const message = hongguoErrorMessage(error, '断开红果账号失败，请稍后重试')
        errorMessage.value = message
        Toast.error(message)
      } finally {
        disconnecting.value = false
      }
    },
  })
}

async function onConnected() {
  qrVisible.value = false
  Toast.success('红果账号连接成功，正在同步数据')
  await loadSnapshot({ silent: true })
  await syncNow()
}

async function openReview(series?: HongguoSeries) {
  const id = requestId
  try {
    const all = await getHongguoSnapshot()
    if (id !== requestId || !all.account.connected) return
    knownSeries.value = collectKnownSeries(all)
    const existing = reviewForSeries(all.reviews, series?.id)
    if (existing) {
      openEditReview(existing)
      return
    }
    editingReview.value = undefined
    reviewInitialSeries.value = series
    reviewModalVisible.value = true
  } catch (error) {
    errorMessage.value = hongguoErrorMessage(error, '短剧资料加载失败，请重试')
  }
}

function openEditReview(review: HongguoReview) {
  editingReview.value = review
  reviewInitialSeries.value = undefined
  reviewModalVisible.value = true
}

async function submitReview(payload: HongguoReviewRequest) {
  reviewSubmitting.value = true
  errorMessage.value = ''
  try {
    await upsertHongguoReview(payload)
    await loadSnapshot({ silent: true })
    reviewModalVisible.value = false
    Toast.success('短剧评价已保存')
  } catch (error) {
    const message = hongguoErrorMessage(error, '短剧评价保存失败，请稍后重试')
    errorMessage.value = message
    Toast.error(message)
  } finally {
    reviewSubmitting.value = false
  }
}

function confirmDeleteReview(review: HongguoReview) {
  Dialog.warning({
    title: '删除短剧评价',
    description: `确定删除《${review.title}》的评价吗？收集到的红果追剧与收藏数据不会受影响。`,
    confirmType: 'danger',
    confirmText: '删除评价',
    cancelText: '取消',
    onConfirm: async () => {
      try {
        await deleteHongguoReview(review.seriesId)
        await loadSnapshot({ silent: true })
        Toast.success('短剧评价已删除')
      } catch (error) {
        const message = hongguoErrorMessage(error, '短剧评价删除失败，请稍后重试')
        errorMessage.value = message
        Toast.error(message)
      }
    },
  })
}

watch([activeTab, page, size, rankingBoard], () => loadSnapshot(), { immediate: true })
</script>

<template>
  <VPageShell>
    <template #header>
      <VPageHeader title="红果追剧">
        <template #icon><RiFilmLine /></template>
        <template #actions>
          <VButton
            as="a"
            href="/hongguo-drama"
            target="_blank"
            rel="noopener noreferrer"
            variant="outline"
          >
            <template #icon><RiExternalLinkLine /></template>
            访问前台
          </VButton>
          <VButton
            v-if="connected"
            variant="outline"
            :loading="refreshing"
            @click="loadSnapshot({ silent: true })"
          >
            <template #icon><RiRefreshLine /></template>
            刷新
          </VButton>
          <VButton
            v-if="connected && canManage"
            color="primary"
            :loading="syncing"
            @click="syncNow"
          >
            立即同步
          </VButton>
        </template>
      </VPageHeader>
    </template>
    <div class="hg-page">
      <VAlert v-if="errorMessage" color="danger" title="操作未完成" :closable="false">
        <template #description>{{ errorMessage }}</template>
        <template #actions>
          <VButton color="secondary" variant="outline" size="sm" @click="loadSnapshot()">
            重新加载
          </VButton>
        </template>
      </VAlert>

      <VCard v-if="loading && !snapshot">
        <div class="loading-panel">
          <VLoading />
        </div>
      </VCard>

      <div v-else-if="snapshot && !connected" class="connect">
        <VCard flush>
          <div class="connect-body">
            <div class="connect-icon"><RiMovie2Line aria-hidden="true" /></div>
            <h2>{{ canManage ? '连接红果账号' : '尚未连接红果账号' }}</h2>
            <p>同步追剧、收藏和预约，在本站管理短剧评价。</p>
            <VButton v-if="canManage" color="primary" size="lg" block @click="qrVisible = true">
              <template #icon><RiQrScan2Line /></template>
              扫码登录红果
            </VButton>
            <VAlert
              color="info"
              variant="soft"
              :closable="false"
              :description="
                canManage
                  ? '本站仅绑定一个红果账号。同步的数据默认仅后台可见，可随时调整公开范围。'
                  : '请联系有管理权限的站点成员连接红果账号。'
              "
            />
          </div>
        </VCard>
      </div>

      <template v-else-if="snapshot && account">
        <VCard flush>
          <div class="account-panel">
            <div class="account-panel__identity">
              <VAvatar :src="account.avatarUrl" :alt="account.displayName" size="lg" />
              <div class="account-panel__copy">
                <div class="account-panel__title">
                  <h2>{{ account.displayName || '红果用户' }}</h2>
                  <VTag color="success" dot rounded>已连接</VTag>
                </div>
                <p>最近同步：{{ formatDateTime(account.lastSyncedAt) }}</p>
                <p>连接时间：{{ formatDateTime(account.connectedAt) }}</p>
              </div>
            </div>
            <div class="hg-toolbar-actions">
              <VButton variant="outline" @click="settingsVisible = true"
                ><template #icon><RiSettings3Line /></template>设置</VButton
              >
              <template v-if="canManage">
                <VButton variant="outline" @click="qrVisible = true">更换账号</VButton>
                <VButton
                  color="danger"
                  variant="outline"
                  :loading="disconnecting"
                  @click="confirmDisconnect"
                >
                  断开连接
                </VButton>
              </template>
            </div>
          </div>
        </VCard>

        <VCard v-if="library">
          <div class="hg-page">
            <div class="hg-toolbar">
              <VTabs
                class="sections"
                variant="outline"
                :active-id="activeTab"
                @update:active-id="navigate({ tab: $event, page: 1 })"
              >
                <VTabItem
                  v-for="tab in tabs"
                  :id="tab.id"
                  :key="tab.id"
                  :label="tab.label"
                  :badge="tab.badge || undefined"
                />
              </VTabs>
              <div class="hg-toolbar-actions">
                <VButton
                  v-if="activeTab === 'reviews' && canManage"
                  color="primary"
                  @click="openReview()"
                  ><template #icon><RiStarLine /></template>写评价</VButton
                >
                <VSegmentedControl
                  aria-label="显示方式"
                  :options="modes"
                  :model-value="mode"
                  @update:model-value="navigate({ view: $event })"
                />
              </div>
            </div>
            <div v-if="activeTab === 'rankings'" class="boards">
              <VSegmentedControl
                :model-value="rankingBoard"
                :options="rankingBoards"
                aria-label="选择榜单"
                @update:model-value="navigate({ board: $event, page: 1 })"
              />
            </div>
            <div v-if="loading" class="loading-panel"><VLoading /></div>
            <template v-else-if="!loadFailed">
              <HongguoLibraryRows
                :library="library"
                :section="activeTab"
                :mode="mode"
                :ranking="ranking"
                :can-manage="canManage"
                @review="openReview"
                @edit="openEditReview"
                @remove="confirmDeleteReview"
                @detail="openDetail"
              />
              <div v-if="activeTab === 'rankings' && ranking" class="hg-pagination">
                <VButton
                  variant="outline"
                  :disabled="ranking.page <= 1"
                  @click="navigate({ page: ranking.page - 1 })"
                  >上一页</VButton
                >
                <span>第 {{ ranking.page }} / {{ ranking.totalPages }} 页</span>
                <VButton
                  variant="outline"
                  :disabled="ranking.page >= ranking.totalPages"
                  @click="navigate({ page: ranking.page + 1 })"
                  >下一页</VButton
                >
              </div>
              <VPagination
                v-else-if="library.total > 0"
                :page="library.page"
                :size="library.size"
                :total="library.total"
                :size-options="sizes"
                @change="paginate"
              />
            </template>
          </div>
        </VCard>
        <HongguoSeriesDetailDrawer
          v-if="detailVisible"
          v-model:loading="detailLoading"
          v-model:detail="detailData"
          v-model:error="detailError"
          :visible="detailVisible"
          :series="detailSeries"
          @close="closeDetail"
        />
        <HongguoVisibilityDrawer
          v-if="settingsVisible"
          :visibility="account.visibility"
          :can-manage="canManage"
          @saved="onSaved"
          @close="settingsVisible = false"
        />
      </template>
    </div>
    <HongguoLoginModal v-if="qrVisible" @close="qrVisible = false" @connected="onConnected" />
    <HongguoReviewModal
      v-model:visible="reviewModalVisible"
      :series-options="knownSeries"
      :review="editingReview"
      :initial-series="reviewInitialSeries"
      :submitting="reviewSubmitting"
      @submit="submitReview"
    />
  </VPageShell>
</template>

<style scoped>
@layer halo-plugins.plugin-hongguo-drama {
  .connect {
    width: min(100%, 28rem);
    margin: clamp(1rem, 9vh, 6rem) auto 0;
  }

  .connect-body {
    display: grid;
    gap: 1.25rem;
    padding: clamp(1.25rem, 4vw, 2rem);
  }

  .connect-icon {
    display: grid;
    place-items: center;
    justify-self: center;
    width: 3.5rem;
    height: 3.5rem;
    border-radius: var(--ui-radius-xl);
    background: var(--ui-color-primary-soft);
    color: var(--ui-color-primary-strong);
    font-size: 1.875rem;
  }

  .connect-body h2 {
    text-align: center;
    font-size: 1.25rem;
    font-weight: 600;
  }

  .connect-body p {
    margin-top: -0.75rem;
    text-align: center;
    font-size: 1rem;
    line-height: 1.6;
    text-wrap: balance;
  }

  .loading-panel {
    display: flex;
    min-height: 14rem;
    align-items: center;
    justify-content: center;
  }

  .account-panel {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    justify-content: space-between;
    gap: 1rem;
    padding: 1rem;
  }

  .account-panel__identity {
    display: flex;
    min-width: 0;
    align-items: center;
    gap: 0.875rem;
  }

  .account-panel__copy {
    min-width: 0;
    overflow-wrap: anywhere;
  }

  .account-panel__title {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: 0.625rem;
    margin-bottom: 0.375rem;
  }

  .account-panel__title h2 {
    margin: 0;
    font-size: 1rem;
    font-weight: 700;
  }

  .account-panel__copy p {
    margin: 0.125rem 0;
    color: var(--ui-color-foreground-secondary);
    font-size: 0.875rem;
  }

  .sections,
  .boards {
    min-width: 0;
    max-width: 100%;
    overflow-x: auto;
  }
}
</style>
