<script setup>
import { computed, ref } from 'vue'
const props = defineProps({ items: Array, view: String })
defineEmits(['open', 'duplicate', 'remove'])
const search = ref('')
const filtered = computed(() =>
  props.items.filter((s) =>
    [s.title, s.objective, s.owner]
      .join(' ')
      .toLowerCase()
      .includes(search.value.trim().toLowerCase()),
  ),
)
</script>
<template>
  <label v-if="items.length" class="field"
    ><input
      type="search"
      v-model="search"
      placeholder="Search title, objective or coach"
      aria-label="Search sessions"
  /></label>
  <section v-if="!filtered.length" class="card empty">
    <h2>
      {{
        items.length
          ? 'No matches'
          : view === 'mine'
            ? 'Build your first session'
            : 'No published sessions yet'
      }}
    </h2>
    <p>
      {{
        items.length
          ? 'Try a different search.'
          : view === 'mine'
            ? 'Start a new session or find drills in Discover.'
            : 'Public training plans will appear here.'
      }}
    </p>
  </section>
  <div class="library">
    <article v-for="s in filtered" :key="s.id" class="card stack tile">
      <div class="row">
        <small class="grow">@{{ s.owner }}</small
        ><span class="badge">{{ s.published ? 'Published' : 'Private' }}</span>
      </div>
      <h2>{{ s.title }}</h2>
      <p class="grow">{{ s.objective }}</p>
      <strong>{{ s.minutes }} min · {{ s.count }} {{ s.count === 1 ? 'drill' : 'drills' }}</strong>
      <small>Updated {{ new Date(s.updated).toLocaleDateString() }}</small>
      <div class="actions divider">
        <button class="primary" @click="$emit('open', s.id, false)">Preview</button>
        <template v-if="view === 'mine'">
          <button @click="$emit('open', s.id, true)">Edit</button>
          <button @click="$emit('duplicate', s.id)">Duplicate</button>
          <button class="danger quiet" @click="$emit('remove', s)">Delete</button>
        </template>
      </div>
    </article>
  </div>
</template>
