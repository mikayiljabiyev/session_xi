<script setup>
import { ref, onMounted } from 'vue'
import { api } from '../api.js'
const props = defineProps({ session: Object })
const emit = defineEmits(['restored', 'close'])
const items = ref([]),
  error = ref(''),
  busy = ref(false)
const url = props.session ? 'sessions/' + props.session.id + '/history' : 'bin'
onMounted(async () => {
  try {
    items.value = await api(url)
  } catch (e) {
    error.value = e.message
  }
})
async function act(item, purge = false) {
  const prompt = purge
    ? 'Permanently erase this session and its versions?'
    : 'Restore as private? Any published link will stop working.'
  if (!window.confirm(prompt)) return
  busy.value = true
  try {
    if (purge) {
      await api('bin/' + item.id, 'DELETE')
      items.value = items.value.filter((i) => i.id !== item.id)
    } else {
      const restored = props.session
        ? await api(url, 'POST', { version: item.revision, revision: props.session.revision })
        : await api('bin/' + item.id, 'POST')
      emit('restored', restored)
    }
  } catch (e) {
    error.value = e.message
  } finally {
    busy.value = false
  }
}
</script>
<template>
  <section class="card stack" :inert="busy">
    <div class="row">
      <h2 class="grow">{{ session ? 'Version history' : 'Recycle bin' }}</h2>
      <button @click="emit('close')">Close</button>
    </div>
    <p v-if="error" role="alert">{{ error }}</p>
    <p v-else-if="!items.length">
      {{ session ? 'No earlier saves yet.' : 'The recycle bin is empty.' }}
    </p>
    <div class="row divider" v-for="item in items" :key="item.id || item.revision">
      <div class="grow">
        <strong>{{ item.title }}</strong
        ><br /><small
          >{{ session ? 'Version ' + item.revision + ' · ' + item.drills + ' drills · ' : ''
          }}{{ new Date(item.updated || item.removed).toLocaleString() }}</small
        >
      </div>
      <button @click="act(item)">{{ session ? 'Restore version' : 'Restore session' }}</button>
      <button v-if="!session" class="danger quiet" @click="act(item, true)">
        Permanently delete
      </button>
    </div>
  </section>
</template>
