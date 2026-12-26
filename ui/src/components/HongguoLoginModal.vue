<script setup lang="ts">
import { VAlert, VButton, VLoading, VModal } from '@halo-dev/components'
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import RiRefreshLine from '~icons/ri/refresh-line'
import {
  hongguoErrorMessage,
  pollHongguoQrLogin,
  startHongguoQrLogin,
  type HongguoQrStart,
} from '@/api/hongguo'

const emit = defineEmits<{ close: []; connected: [] }>()
const challenge = ref<HongguoQrStart>()
const state = ref<'loading' | 'pending' | 'scanned' | 'expired' | 'failed'>('loading')
const error = ref('')
const seconds = ref(0)
const countdown = computed(() => {
  const pad = (value: number) => String(value).padStart(2, '0')
  return pad(Math.floor(seconds.value / 60)) + ':' + pad(seconds.value % 60)
})
let pollTimer: number | undefined
let clockTimer: number | undefined
let closed = false
let polling = false

function clearTimers() {
  window.clearTimeout(pollTimer)
  window.clearInterval(clockTimer)
}

function stop() {
  closed = true
  clearTimers()
}

function close() {
  stop()
  emit('close')
}

function fail(message: string) {
  clearTimers()
  error.value = message
  state.value = 'failed'
}

function expire() {
  clearTimers()
  state.value = 'expired'
}

function updateClock() {
  if (!challenge.value) return
  seconds.value = Math.max(0, Math.ceil(challenge.value.expiresAt - Date.now() / 1000))
  // A confirmation sent before expiry can still be in flight at 00:00.
  if (!seconds.value && !polling) expire()
}

async function start() {
  clearTimers()
  challenge.value = undefined
  state.value = 'loading'
  try {
    const result = await startHongguoQrLogin()
    if (closed) return
    challenge.value = result
    state.value = 'pending'
    updateClock()
    if (!seconds.value) return
    clockTimer = window.setInterval(updateClock, 1000)
    pollTimer = window.setTimeout(poll, 2000)
  } catch (cause) {
    if (!closed) fail(hongguoErrorMessage(cause, '获取登录二维码失败，请重试'))
  }
}

async function poll() {
  if (closed || !challenge.value) return
  updateClock()
  if (!seconds.value) return
  polling = true
  try {
    const result = await pollHongguoQrLogin(challenge.value.attemptId)
    if (closed) return
    switch (result.status) {
      case 'CONFIRMED':
        stop()
        emit('connected')
        return
      case 'PENDING':
      case 'SCANNED':
        if (result.status === 'SCANNED') state.value = 'scanned'
        if (!seconds.value) return expire()
        pollTimer = window.setTimeout(poll, 2000)
        return
      case 'EXPIRED':
        return expire()
      default:
        fail('无法识别登录状态，请重新获取二维码')
    }
  } catch (cause) {
    if (!closed) fail(hongguoErrorMessage(cause, '登录状态检查失败，请重新获取二维码'))
  } finally {
    polling = false
  }
}

onMounted(start)
onBeforeUnmount(stop)
</script>

<template>
  <VModal visible title="扫码登录红果" :width="420" mount-to-body @update:visible="close">
    <div class="login-panel">
      <p>
        确认后，本站会保存登录凭据并同步追剧、收藏和预约。换绑其他账号会替换原剧库、保留本地评价，并关闭全部公开选项。
      </p>
      <template v-if="state === 'expired' || state === 'failed'">
        <VAlert v-if="state === 'expired'" color="warning" title="二维码已过期" :closable="false" />
        <VAlert v-else color="danger" title="登录未完成" :description="error" :closable="false" />
        <VButton color="primary" block @click="start">
          <template #icon><RiRefreshLine /></template>
          重新获取二维码
        </VButton>
      </template>
      <template v-else>
        <div class="qr-frame">
          <img v-if="challenge" :src="challenge.imageDataUrl" alt="红果登录二维码" />
          <VLoading v-else />
        </div>
        <div v-if="challenge" class="qr-clock" role="timer">
          剩余时间 <strong>{{ countdown }}</strong>
        </div>
        <VAlert
          v-if="state === 'scanned'"
          color="success"
          title="已扫码，请在手机上确认登录"
          :closable="false"
        />
        <VAlert
          v-else
          color="info"
          :title="challenge ? '请使用红果短剧 App 扫描二维码' : '正在获取登录二维码'"
          :closable="false"
        />
      </template>
    </div>
    <template #footer>
      <div class="hg-modal-actions">
        <VButton variant="outline" @click="close">关闭</VButton>
      </div>
    </template>
  </VModal>
</template>

<style scoped>
@layer halo-plugins.plugin-hongguo-drama {
  .login-panel {
    display: grid;
    gap: 1rem;
    color: var(--ui-color-foreground);
  }

  .qr-frame {
    display: grid;
    place-items: center;
    justify-self: center;
    width: min(15rem, 100%);
    aspect-ratio: 1;
    border: 1px solid var(--ui-color-border);
    border-radius: var(--ui-radius-lg);
    overflow: hidden;
  }

  .qr-frame img {
    width: 100%;
    aspect-ratio: 1;
    object-fit: contain;
    padding: 0.75rem;
    /* Preserve a white quiet zone for scanning in dark mode. */
    background: white;
  }

  .qr-clock {
    text-align: center;
    font-size: 1rem;
    font-variant-numeric: tabular-nums;
  }

  .qr-clock strong {
    margin-inline-start: 0.375rem;
  }
}
</style>
