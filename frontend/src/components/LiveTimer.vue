<script setup>
import { computed, ref, onUnmounted } from 'vue'
import { clock, timeline, position } from '../timer.js'
import DrillCard from './DrillCard.vue'
const props = defineProps({ plan: Object, credits: Object })
defineEmits(['finish'])
const schedule = timeline(props.plan.drills)
const total = schedule.at(-1).end
const elapsed = ref(0),
  running = ref(false)
const now = computed(() => position(schedule, elapsed.value))
const entry = computed(() => props.plan.drills[now.value.index])
let anchor = 0
function tick() {
  if (!running.value) return
  elapsed.value = Math.min(total, Math.max(0, Date.now() - anchor))
  if (elapsed.value >= total) running.value = false
}
function toggle() {
  if (running.value) {
    tick()
    running.value = false
  } else {
    anchor = Date.now() - elapsed.value
    running.value = true
  }
}
function jump(index) {
  elapsed.value = schedule[index]?.start ?? total
  anchor = Date.now() - elapsed.value
  if (elapsed.value === total) running.value = false
}
function reset() {
  running.value = false
  jump(0)
}
const interval = setInterval(tick, 250)
document.addEventListener('visibilitychange', tick)
onUnmounted(() => {
  clearInterval(interval)
  document.removeEventListener('visibilitychange', tick)
})
</script>
<template>
  <section class="stack">
    <div class="hero stack">
      <div class="row">
        <small class="grow">{{ plan.title }}</small
        ><button @click="$emit('finish')">Exit timer</button>
      </div>
      <h2 aria-live="polite">{{ entry ? entry.drill.name : 'Training complete' }}</h2>
      <b class="clock">{{ clock(now.left) }}</b>
      <progress :max="total" :value="elapsed" aria-label="Session progress"></progress>
      <div class="row">
        <span class="grow">{{ clock(total - elapsed) }} left in session</span>
        <span v-if="entry">Drill {{ now.index + 1 }} of {{ schedule.length }}</span>
      </div>
      <div class="actions">
        <button v-if="entry" @click="toggle">
          {{ running ? 'Pause' : elapsed ? 'Resume' : 'Start' }}
        </button>
        <button v-if="entry" :disabled="now.index === 0" @click="jump(now.index - 1)">
          Previous drill
        </button>
        <button v-if="entry" @click="jump(now.index + 1)">
          {{ now.index === schedule.length - 1 ? 'Finish' : 'Next drill' }}
        </button>
        <button @click="reset">Reset</button>
      </div>
      <span v-if="entry && plan.drills[now.index + 1]"
        >Next · {{ plan.drills[now.index + 1].drill.name }}</span
      >
    </div>
    <DrillCard
      v-if="entry"
      :key="entry.drill.id"
      :model-value="entry"
      preview
      :index="now.index"
      :credit="credits[entry.drill.id]?.coach"
    />
  </section>
</template>
<style scoped>
.clock {
  font: 700 clamp(4rem, 14vw, 7rem)/1 system-ui;
  font-variant-numeric: tabular-nums;
  color: #caff72;
  letter-spacing: -0.06em;
}
progress {
  width: 100%;
  height: 10px;
  accent-color: #caff72;
}
</style>
