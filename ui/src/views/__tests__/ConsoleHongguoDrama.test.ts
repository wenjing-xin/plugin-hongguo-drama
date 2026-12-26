import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { VAlert, VModal, VPagination, VSwitch, VTabs } from '@halo-dev/components'
import { reactive } from 'vue'
import ConsoleHongguoDrama from '../ConsoleHongguoDrama.vue'

const { request, has } = vi.hoisted(() => ({
  request: vi.fn<(config: { url: string; method: string }) => Promise<unknown>>(),
  has: vi.fn<(permissions: string[]) => boolean>(),
}))
vi.mock('@halo-dev/api-client', () => ({
  axiosInstance: { defaults: {}, request, get: (url: string) => request({ url, method: 'GET' }) },
}))
vi.mock('@halo-dev/ui-shared', () => ({ utils: { permission: { has } } }))

const route = reactive<{ query: Record<string, string> }>({ query: {} })
vi.mock('vue-router', async (original) => ({
  ...(await original<typeof import('vue-router')>()),
  useRoute: () => route,
  useRouter: () => ({
    replace: ({ query }: { query: Record<string, string> }) => {
      route.query = query
    },
  }),
}))

const path = '/apis/console.api.hongguo.webjing.com/v1alpha1/hongguo-account'
const firstPage = path + '/library?section=history&page=1&size=12'
const pageResponse = (snapshot: unknown, page = 1, total = 0) =>
  response({
    snapshot,
    page,
    size: 12,
    total,
    historyCount: total,
    favoritesCount: 0,
    reservationsCount: 0,
    reviewsCount: 0,
    reviewedIds: [],
  })
const disconnected = {
  history: [],
  favorites: [],
  reservationsOffline: [],
  reservationsOnline: [],
  reviews: [],
  account: { connected: false, visibility: {} },
}
const connected = {
  ...disconnected,
  account: { connected: true, displayName: '测试用户', visibility: {} },
}
const imageDataUrl = 'data:image/png;base64,AA=='
const challenge = () => ({ attemptId: 'test', imageDataUrl, expiresAt: Date.now() / 1000 + 60 })
const response = (data: unknown) => ({ data })
function render() {
  return mount(ConsoleHongguoDrama, {
    attachTo: document.body,
    global: { stubs: { FormKit: true, HongguoReviewModal: true } },
  })
}
let wrapper: ReturnType<typeof render>
async function openLogin() {
  wrapper = render()
  await flushPromises()
  expect(request).toHaveBeenCalledWith(expect.objectContaining({ url: firstPage, method: 'GET' }))
  await wrapper.get('button').trigger('click')
  await flushPromises()
  expect(wrapper.findComponent(VModal).exists()).toBe(true)
  expect(request).toHaveBeenCalledWith(
    expect.objectContaining({ url: path + '/qr', method: 'POST' }),
  )
}

beforeEach(() => {
  vi.useFakeTimers({
    toFake: ['setTimeout', 'clearTimeout', 'setInterval', 'clearInterval', 'Date'],
  })
  vi.stubGlobal(
    'ResizeObserver',
    class {
      observe() {}
      unobserve() {}
      disconnect() {}
    },
  )
  has.mockReturnValue(true)
  route.query = {}
  request.mockReset().mockResolvedValueOnce(pageResponse(disconnected))
})
afterEach(() => {
  wrapper?.unmount()
  vi.useRealTimers()
  vi.unstubAllGlobals()
})

describe('红果控制台', () => {
  it('页头链接始终在新标签打开主题页，不携带后台参数', async () => {
    route.query = { view: 'list', tab: 'favorites' }
    wrapper = render()
    await flushPromises()
    const link = wrapper.get('a[href="/hongguo-drama"]')
    expect(link.text()).toContain('访问前台')
    expect(link.attributes('target')).toBe('_blank')
    expect(link.attributes('rel')).toContain('noopener')
  })

  it('只读用户可查看连接状态，不能发起登录', async () => {
    has.mockReturnValue(false)
    wrapper = render()
    await flushPromises()
    expect(wrapper.text()).toContain('尚未连接红果账号')
    expect(wrapper.find('button').exists()).toBe(false)
  })

  it('用 Halo 提示和服务端到期时间倒计时，归零时停止轮询', async () => {
    request
      .mockResolvedValueOnce(response(challenge()))
      .mockResolvedValue(response({ status: 'PENDING' }))
    await openLogin()
    const timer = () => document.querySelector('[role="timer"]')?.textContent
    expect(wrapper.findComponent(VAlert).exists()).toBe(true)
    expect(document.body.textContent).toContain('红果短剧 App')
    expect(timer()).toContain('01:00')
    await vi.advanceTimersByTimeAsync(1000)
    expect(timer()).toContain('00:59')
    vi.setSystemTime(Date.now() + 60000)
    await vi.advanceTimersByTimeAsync(3000)
    expect(document.body.textContent).toContain('二维码已过期')
    expect(document.querySelector('img[alt="红果登录二维码"]')).toBeNull()
    expect(request).toHaveBeenCalledTimes(2)
  })

  it('在弹窗内显示服务端登录错误并允许重新取码', async () => {
    request.mockResolvedValueOnce(response(challenge())).mockRejectedValueOnce({
      response: { data: { detail: '官网尚未下发登录态，请重新扫码' } },
    })
    await openLogin()
    await vi.advanceTimersByTimeAsync(2000)
    expect(document.body.textContent).toContain('官网尚未下发登录态，请重新扫码')
    expect(document.body.textContent).toContain('重新获取二维码')
    expect(request).toHaveBeenCalledTimes(3)
  })

  it('通过实际生成客户端发起扫码，确认后只同步一次', async () => {
    request
      .mockResolvedValueOnce(response(challenge()))
      .mockResolvedValueOnce(response({ status: 'SCANNED' }))
      .mockResolvedValueOnce(response({ status: 'CONFIRMED' }))
      .mockResolvedValueOnce(pageResponse(connected))
      .mockResolvedValueOnce(response({ snapshot: connected, warnings: [] }))
      .mockResolvedValueOnce(pageResponse(connected))
    await openLogin()
    expect(document.querySelector('img[alt="红果登录二维码"]')?.getAttribute('src')).toBe(
      imageDataUrl,
    )
    await vi.advanceTimersByTimeAsync(2000)
    expect(request).toHaveBeenCalledWith(
      expect.objectContaining({ url: path + '/qr?attemptId=test', method: 'GET' }),
    )
    expect(document.body.textContent).toContain('已扫码')
    await vi.advanceTimersByTimeAsync(6000)
    expect(wrapper.text()).toContain('测试用户')
    expect(request).toHaveBeenCalledTimes(7)
    expect(request).toHaveBeenLastCalledWith(expect.objectContaining({ url: firstPage }))
    expect(request).toHaveBeenNthCalledWith(
      6,
      expect.objectContaining({ url: path + '/sync', method: 'POST' }),
    )
  })

  it('过期后可以重新取码，关闭后忽略迟到的确认结果', async () => {
    let confirm!: (value: unknown) => void
    const pending = new Promise((resolve) => {
      confirm = resolve
    })
    request
      .mockResolvedValueOnce(response(challenge()))
      .mockResolvedValueOnce(response({ status: 'EXPIRED' }))
      .mockResolvedValueOnce(response(challenge()))
      .mockReturnValueOnce(pending)
    await openLogin()
    await vi.advanceTimersByTimeAsync(2000)
    const button = (label: string) =>
      Array.from(document.querySelectorAll('button')).find((b) => b.textContent?.trim() === label)!
    button('重新获取二维码').click()
    await flushPromises()
    await vi.advanceTimersByTimeAsync(2000)
    button('关闭').click()
    confirm(response({ status: 'CONFIRMED' }))
    await vi.advanceTimersByTimeAsync(4000)
    expect(request).toHaveBeenCalledTimes(5)
    expect(wrapper.findComponent(VModal).exists()).toBe(false)
    expect(wrapper.get('button').text()).toContain('扫码登录红果')
  })

  it('分页只请求目标页，切换视图保留页码，切换栏目重置页码', async () => {
    const row = {
      series: { id: '321', title: '春日来信', coverUrl: 'https://example.invalid/a.jpg' },
      episodeIndex: 1,
      duration: 40000,
      position: 10000,
    }
    const snapshot = { ...connected, history: [row] }
    request
      .mockReset()
      .mockResolvedValueOnce(pageResponse(snapshot, 1, 13))
      .mockResolvedValueOnce(pageResponse(snapshot, 2, 13))
      .mockResolvedValueOnce(pageResponse(connected))
    wrapper = render()
    await flushPromises()
    expect(wrapper.get('.card-grid img').attributes('alt')).toBe('春日来信')
    wrapper.getComponent(VPagination).vm.$emit('change', { page: 2, size: 12 })
    await flushPromises()
    expect(request).toHaveBeenLastCalledWith(
      expect.objectContaining({ url: path + '/library?section=history&page=2&size=12' }),
    )
    await wrapper
      .findAll('button')
      .find((b) => b.text() === '列表')!
      .trigger('click')
    await flushPromises()
    expect(wrapper.get('.list-view').text()).toContain('看到第 2 集')
    expect(route.query).toMatchObject({ view: 'list', page: 2 })
    expect(request).toHaveBeenCalledTimes(2)
    wrapper.getComponent(VTabs).vm.$emit('update:activeId', 'favorites')
    await flushPromises()
    expect(request).toHaveBeenLastCalledWith(
      expect.objectContaining({ url: path + '/library?section=favorites&page=1&size=12' }),
    )
    expect(wrapper.text()).toContain('暂无收藏的短剧')
  })

  it('通过剧集编号打开详情抽屉，显示官网返回的简介', async () => {
    const series = { id: '123456789', title: '春日来信', coverUrl: '' }
    request
      .mockReset()
      .mockResolvedValueOnce(
        pageResponse({ ...connected, history: [{ series, episodeIndex: 1 }] }, 1, 1),
      )
      .mockResolvedValueOnce(
        response({ ...series, description: '一封来自春天的信', badge: '全 12 集' }),
      )
    wrapper = render()
    await flushPromises()
    expect(wrapper.getComponent(VTabs).props('variant')).toBe('outline')
    await wrapper.get('.card-grid h3').trigger('click')
    await flushPromises()
    expect(request).toHaveBeenLastCalledWith(
      expect.objectContaining({ url: path + '/series?seriesId=123456789', method: 'GET' }),
    )
    expect(document.body.querySelector('.hg-detail-drawer')?.textContent).toContain(
      '一封来自春天的信',
    )
  })

  it('设置抽屉取消时丢弃草稿，保存后保留新公开范围', async () => {
    request
      .mockReset()
      .mockResolvedValueOnce(
        pageResponse({
          ...connected,
          account: { ...connected.account, visibility: { profile: false } },
        }),
      )
      .mockResolvedValueOnce(response({ snapshot: { account: { visibility: { profile: true } } } }))
    wrapper = render()
    await flushPromises()
    const click = async (label: string) => {
      Array.from(document.querySelectorAll('button'))
        .find((b) => b.textContent?.trim() === label)!
        .click()
      await flushPromises()
    }
    expect(wrapper.findComponent(VSwitch).exists()).toBe(false)
    await click('设置')
    wrapper.getComponent(VSwitch).vm.$emit('update:modelValue', true)
    await click('取消')
    expect(request).toHaveBeenCalledTimes(1)
    await click('设置')
    expect(wrapper.getComponent(VSwitch).props('modelValue')).toBe(false)
    wrapper.getComponent(VSwitch).vm.$emit('update:modelValue', true)
    await flushPromises()
    await click('保存公开范围')
    expect(request).toHaveBeenLastCalledWith(
      expect.objectContaining({ url: path + '/visibility', method: 'PUT' }),
    )
    await click('设置')
    expect(wrapper.getComponent(VSwitch).props('modelValue')).toBe(true)
  })
})
