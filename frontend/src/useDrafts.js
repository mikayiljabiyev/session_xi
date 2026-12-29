import { ref, watch, onUnmounted } from 'vue'
import { api } from './api.js'
import { draftKey, drafts, erase, put, seal, encodeDraft, decodeDraft } from './local.js'

const endpoint = (id) => 'drafts/' + id.split(':').at(-1)
const config = () => ({ signal: AbortSignal.timeout(6000) })
const newId = (name) => 'draft:' + name + ':' + crypto.randomUUID()

export function mergeDrafts(local, remote) {
  if (!remote) return local
  const result = new Map(remote.map((d) => [d.id, d]))
  for (const d of local) {
    if (d.synced) continue
    const server = result.get(d.id)
    if (d.version !== server?.version || (server && !d.version)) {
      // Show both edits. The local copy will get its own server ID before showing the list.
      result.set(d.id, { ...d, conflict: true })
      if (server) result.set(server.id + ':remote', { ...server, remote: true })
    } else result.set(d.id, d)
  }
  return [...result.values()].sort((a, b) => b.time - a.time)
}

export function useDrafts({ user, editing, dirty, plan, current, sources, credits }) {
  const saved = ref([]),
    status = ref(''),
    protectedDraft = ref(false)
  let key,
    active,
    timer,
    queue = Promise.resolve(),
    generation = 0
  async function connect() {
    key = null
    saved.value = []
    key = await draftKey(await api('vault'))
  }
  async function refresh() {
    if (!key) return
    await queue
    const [local, remote] = await Promise.all([
      drafts(user.value, key).catch(() => []),
      api('drafts', 'GET', undefined, config())
        .then(async (rows) => {
          const decoded = await Promise.allSettled(
            rows.map((row) => decodeDraft(key, user.value, row)),
          )
          return decoded.filter((r) => r.status === 'fulfilled').map((r) => r.value)
        })
        .catch(() => null),
    ])
    const merged = mergeDrafts(local, remote)
    // Move the unsynced edit before either version can replace its device record.
    for (const draft of merged.filter((d) => d.conflict)) {
      const id = newId(user.value)
      const copy = { ...draft, id, version: undefined, conflict: false, forked: true }
      await put(await seal(key, id, copy))
      await erase(draft.id)
      Object.assign(draft, copy)
    }
    saved.value = merged.map((d) => ({ ...d, remote: false }))
  }
  function begin(draft) {
    clearTimeout(timer)
    generation++
    active = { id: draft?.id || newId(user.value), version: draft?.version }
    protectedDraft.value = false
    status.value = key ? '' : 'Draft recovery unavailable. Save manually.'
  }
  async function clear(draft) {
    clearTimeout(timer)
    generation++
    await queue
    const record = draft || active
    if (!record) return
    if (record.version)
      await api(endpoint(record.id) + '/' + record.version, 'DELETE', undefined, config())
    await erase(record.id)
    if (record === active) begin()
    saved.value = saved.value.filter((d) => d !== draft)
  }
  function write() {
    clearTimeout(timer)
    if (!editing.value || !active) return queue
    if (!key) return Promise.resolve(false)
    const seq = ++generation
    const record = active
    const accountKey = key
    const meta = current.value && { id: current.value.id, revision: current.value.revision }
    const data = dirty.value
      ? JSON.parse(
          JSON.stringify({
            id: record.id,
            meta,
            plan: plan.value,
            sources: sources.value,
            credits: credits.value,
            time: Date.now(),
          }),
        )
      : null
    const notify = (ok, message) => {
      if (seq === generation) {
        protectedDraft.value = ok
        status.value = message
      }
      return ok
    }
    queue = queue
      .then(async () => {
        if (!data) {
          if (record.version)
            await api(endpoint(record.id) + '/' + record.version, 'DELETE', undefined, config())
          record.version = undefined
          await erase(record.id)
          return notify(true, '')
        }
        const row = await seal(accountKey, record.id, data)
        const local = await put({ ...row, version: record.version }).then(
          () => true,
          () => false,
        )
        if (local) notify(true, 'Draft saved on device · syncing…')
        const version = crypto.randomUUID()
        try {
          await api(
            endpoint(record.id),
            'PUT',
            { previous: record.version, version, payload: encodeDraft(row) },
            config(),
          )
          record.version = version
          await put({ ...row, version, synced: true }).catch(() => {})
          return notify(true, 'Draft synced')
        } catch (e) {
          if (!local) return notify(false, 'Draft failed. Save the session before leaving.')
          return notify(
            true,
            e.status === 409
              ? 'Device copy kept · another device changed this draft'
              : 'Draft saved on this device only',
          )
        }
      })
      .catch(() => notify(false, 'Draft failed. Save the session before leaving.'))
    return queue
  }
  function schedule() {
    if (!editing.value || !key) return
    clearTimeout(timer)
    generation++
    protectedDraft.value = false
    status.value = dirty.value ? 'Saving draft…' : ''
    timer = setTimeout(write, 500)
  }
  watch([plan, dirty], schedule, { deep: true })
  function visibilityChanged() {
    if (document.hidden && dirty.value) write()
  }
  function reconnect() {
    if (dirty.value) write()
  }
  document.addEventListener('visibilitychange', visibilityChanged)
  window.addEventListener('online', reconnect)
  onUnmounted(() => {
    clearTimeout(timer)
    document.removeEventListener('visibilitychange', visibilityChanged)
    window.removeEventListener('online', reconnect)
  })
  return { saved, status, protectedDraft, begin, connect, refresh, write, clear }
}
