// Store authenticated ciphertext only. No server credentials enter IndexedDB.
const bytes = new TextEncoder()
const text = new TextDecoder()
const random = (n) => crypto.getRandomValues(new Uint8Array(n))
const usage = ['encrypt', 'decrypt']

export async function draftKey(hex) {
  return crypto.subtle.importKey(
    'raw',
    Uint8Array.from(hex.match(/../g), (n) => parseInt(n, 16)),
    'AES-GCM',
    false,
    usage,
  )
}

async function offlineKey(password, salt) {
  const material = await crypto.subtle.importKey('raw', bytes.encode(password), 'PBKDF2', false, [
    'deriveKey',
  ])
  return crypto.subtle.deriveKey(
    { name: 'PBKDF2', hash: 'SHA-256', iterations: 600000, salt },
    material,
    { name: 'AES-GCM', length: 256 },
    false,
    usage,
  )
}

export async function seal(key, id, data) {
  const iv = random(12)
  const encrypted = await crypto.subtle.encrypt(
    { name: 'AES-GCM', iv, additionalData: bytes.encode(id) },
    key,
    bytes.encode(JSON.stringify(data)),
  )
  return { id, iv, encrypted }
}
export async function unseal(key, { id, iv, encrypted }) {
  const raw = await crypto.subtle.decrypt(
    { name: 'AES-GCM', iv, additionalData: bytes.encode(id) },
    key,
    encrypted,
  )
  return JSON.parse(text.decode(raw))
}

let connection
function database() {
  return (connection ??= new Promise((resolve, reject) => {
    const request = indexedDB.open('session-xi', 1)
    request.onupgradeneeded = () => request.result.createObjectStore('private', { keyPath: 'id' })
    request.onsuccess = () => resolve(request.result)
    request.onerror = () => reject(request.error)
  }))
}
async function transaction(action, mode = 'readonly') {
  const db = await database()
  return new Promise((resolve, reject) => {
    const tx = db.transaction('private', mode)
    const request = action(tx.objectStore('private'))
    tx.oncomplete = () => resolve(request.result)
    tx.onabort = () => reject(tx.error)
  })
}

export const erase = (id) => transaction((store) => store.delete(id), 'readwrite')
export const put = (record) => transaction((store) => store.put(record), 'readwrite')
const prefix = (value) => IDBKeyRange.bound(value, value + '\uffff')
export async function drafts(name, key) {
  const rows = await transaction((store) => store.getAll(prefix('draft:' + name + ':')))
  const decoded = await Promise.allSettled(
    rows.map(async (row) => ({
      ...(await unseal(key, row)),
      version: row.version,
      synced: row.synced,
    })),
  )
  return decoded
    .filter((x) => x.status === 'fulfilled')
    .map((x) => x.value)
    .sort((a, b) => b.time - a.time)
}

export async function saveOffline(coach, password, items) {
  if (password.length < 12)
    throw new Error('Choose an offline passphrase of at least 12 characters.')
  const salt = random(16)
  const id = 'offline:' + coach
  const key = await offlineKey(password, salt)
  await put({ ...(await seal(key, id, { items, time: Date.now() })), salt })
}

export async function loadOffline(coach, password) {
  const record = await transaction((store) => store.get('offline:' + coach.toLowerCase()))
  if (!record) throw new Error('No offline pack on this device for that username.')
  try {
    return await unseal(await offlineKey(password, record.salt), record)
  } catch {
    throw new Error('Unable to unlock this pack. Check the offline passphrase.')
  }
}

export function encodeDraft({ iv, encrypted }) {
  const data = new Uint8Array(12 + encrypted.byteLength)
  data.set(iv)
  data.set(new Uint8Array(encrypted), 12)
  let raw = ''
  for (let i = 0; i < data.length; i += 8192)
    raw += String.fromCharCode(...data.subarray(i, i + 8192))
  return btoa(raw)
}
export async function decodeDraft(key, name, { id, payload, version }) {
  const data = Uint8Array.from(atob(payload), (c) => c.charCodeAt(0))
  const fullId = 'draft:' + name + ':' + id
  const draft = await unseal(key, { id: fullId, iv: data.slice(0, 12), encrypted: data.slice(12) })
  return { ...draft, id: fullId, version, synced: true }
}
