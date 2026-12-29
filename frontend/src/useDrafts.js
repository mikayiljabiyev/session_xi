import { ref, watch } from 'vue'
import { api } from './api.js'
import { draftKey, drafts, erase, put, seal } from './local.js'

export function useDrafts({ user, editing, dirty, plan, current, sources, credits }) {
  const saved = ref([]),
    status = ref('')
  let key,
    id,
    timer,
    queue = Promise.resolve(),
    generation = 0
  async function connect() {
    if (!user.value) return
    key = await draftKey(await api('vault'))
    await refresh()
  }
  async function refresh() {
    if (!key) return
    await queue
    try {
      saved.value = await drafts(user.value, key)
    } catch {
      key = null
      saved.value = []
      status.value = 'Device drafts unavailable. Save manually.'
    }
  }
  function begin(existing) {
    clearTimeout(timer)
    generation++
    id = existing || 'draft:' + user.value + ':' + crypto.randomUUID()
    status.value = key ? '' : 'Device drafts unavailable. Save manually.'
  }
  function write() {
    clearTimeout(timer)
    if (!key || !editing.value || !id) return queue
    const seq = ++generation
    const draftId = id
    const accountKey = key
    const metadata = current.value && {
      id: current.value.id,
      owner: user.value,
      revision: current.value.revision,
      published: current.value.published,
    }
    const data = dirty.value
      ? JSON.parse(
          JSON.stringify({
            id,
            meta: metadata,
            plan: plan.value,
            sources: sources.value,
            credits: credits.value,
            time: Date.now(),
          }),
        )
      : null
    queue = queue
      .then(async () => {
        if (data) await put(await seal(accountKey, draftId, data))
        else await erase(draftId)
        if (seq === generation) status.value = data ? 'Draft saved on this device' : ''
      })
      .catch(() => {
        status.value = 'Draft storage unavailable. Save manually.'
      })
    return queue
  }
  function schedule() {
    if (!editing.value || !key) return
    clearTimeout(timer)
    generation++
    status.value = dirty.value ? 'Saving draft…' : ''
    timer = setTimeout(write, 400)
  }
  watch([plan, dirty], schedule, { deep: true })
  document.addEventListener('visibilitychange', () => {
    if (document.hidden && dirty.value) write()
  })
  async function clear(draftId = id) {
    if (draftId === id) {
      clearTimeout(timer)
      generation++
      status.value = ''
    }
    await queue
    await erase(draftId)
    saved.value = saved.value.filter((d) => d.id !== draftId)
  }
  return { saved, status, begin, connect, refresh, write, clear }
}
