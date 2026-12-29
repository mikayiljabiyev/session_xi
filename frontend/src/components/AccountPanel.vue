<script setup>
import { ref } from 'vue'
import { api } from '../api.js'
import { erase, saveOffline } from '../local.js'
const props = defineProps({ coach: String, items: Array })
const password = ref(''),
  passphrase = ref(''),
  code = ref(''),
  busy = ref(false),
  message = ref(''),
  failure = ref('')
const selection = ref([])
async function act(task) {
  busy.value = true
  failure.value = message.value = code.value = ''
  try {
    message.value = await task()
  } catch (e) {
    failure.value = e.message
  } finally {
    busy.value = false
    password.value = passphrase.value = ''
  }
}
async function recover() {
  code.value = await api('recovery', 'POST', { password: password.value })
  return 'Save this single-use code in your password manager. It replaces your previous code.'
}
async function revoke() {
  const count = await api('revoke', 'POST', {})
  return 'Other logins revoked — ' + count
}
async function pack() {
  if (!navigator.serviceWorker?.controller && !(await navigator.serviceWorker?.getRegistration()))
    throw new Error('Offline packs need the production build and service worker support.')
  await Promise.race([
    navigator.serviceWorker.ready,
    new Promise((_, reject) =>
      setTimeout(
        () => reject(new Error('Offline files are still installing. Try again after reloading.')),
        15000,
      ),
    ),
  ])
  const plans = []
  for (const id of selection.value) {
    const item = await api('sessions/' + id)
    if (item.owner !== props.coach) throw new Error('Sign in again before saving this pack.')
    plans.push(item)
  }
  await saveOffline(props.coach, passphrase.value, plans)
  return 'Offline pack saved. Open Offline from the navigation bar to unlock it.'
}
async function clear() {
  await erase('offline:' + props.coach)
  return 'Offline pack removed from this browser.'
}
</script>
<template>
  <h1>Account & offline access</h1>
  <p v-if="failure" class="warning" role="alert">{{ failure }}</p>
  <p v-if="message" class="success" role="status">{{ message }}</p>
  <div class="grid" :inert="busy">
    <section class="card stack">
      <h2>Account security</h2>
      <p>
        Sign out other devices without ending this login. Downloaded offline packs remain on those
        devices.
      </p>
      <button @click="act(revoke)">Sign out other devices</button>
      <form class="stack divider" @submit.prevent="act(recover)">
        <h2>Recovery code</h2>
        <p>Generate a code now so you can reset your password later.</p>
        <label class="field"
          >Current password<input
            type="password"
            autocomplete="current-password"
            required
            v-model="password"
        /></label>
        <button>Generate recovery code</button>
        <code v-if="code">{{ code }}</code>
      </form>
    </section>
    <form class="card stack" @submit.prevent="act(pack)">
      <h2>Take sessions offline</h2>
      <p>
        Choose up to 20 saved sessions. This replaces your previous pack on this browser. Packs are
        read-only snapshots that stay after sign-out.
      </p>
      <div class="picker stack">
        <label v-for="s in items" :key="s.id"
          ><input
            type="checkbox"
            :value="s.id"
            v-model="selection"
            :disabled="selection.length >= 20 && !selection.includes(s.id)"
          />
          {{ s.title }} · {{ s.minutes }} min</label
        >
        <p v-if="!items.length">Save a session to get started.</p>
      </div>
      <label class="field"
        >Offline passphrase<input
          required
          minlength="12"
          autocomplete="new-password"
          type="password"
          v-model="passphrase"
          placeholder="Use a separate passphrase"
      /></label>
      <button class="primary" :disabled="!selection.length">
        Save offline pack ({{ selection.length }})
      </button>
      <button type="button" class="quiet danger" @click="act(clear)">Remove offline pack</button>
    </form>
  </div>
</template>
