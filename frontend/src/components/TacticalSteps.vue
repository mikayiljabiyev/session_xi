<script setup>
import { interpolate } from '../tactics.js'
import { computed, ref, watch, onUnmounted, shallowRef } from 'vue'
import PitchDiagram from './PitchDiagram.vue'
const diagram = defineModel({ required: true })
const props = defineProps({ preview: Boolean })
const index = ref(0),
  version = ref(0)
const frames = computed(() => [diagram.value, ...(diagram.value.steps || [])])
const frame = computed(() => frames.value[index.value])
watch(
  () => props.preview,
  () => (index.value = 0),
)
const stage = ref(null),
  expanded = ref(false),
  playing = ref(false),
  animated = shallowRef(null)
const speed = ref(1)
let request
function stop() {
  cancelAnimationFrame(request)
  playing.value = false
  animated.value = null
}
function play() {
  if (playing.value) {
    stop()
    return
  }
  if (index.value === frames.value.length - 1) index.value = 0
  playing.value = true
  let start
  function tick(now) {
    if (!playing.value) return
    start ??= now
    const progress = Math.min(1, ((now - start) * speed.value) / 1800)
    const next = frames.value[index.value + 1]
    if (!next) {
      stop()
      return
    }
    animated.value = interpolate(frame.value, next, progress)
    if (progress === 1) {
      index.value++
      start = now
      if (index.value === frames.value.length - 1) {
        stop()
        return
      }
    }
    request = requestAnimationFrame(tick)
  }
  request = requestAnimationFrame(tick)
}
async function toggle() {
  if (expanded.value) {
    if (document.fullscreenElement === stage.value) await document.exitFullscreen()
    expanded.value = false
  } else {
    expanded.value = true
    try {
      await stage.value.requestFullscreen?.()
    } catch {
      /* CSS fills the viewport when native fullscreen is unavailable. */
    }
    stage.value.focus()
  }
}
function syncScreen() {
  expanded.value = document.fullscreenElement === stage.value
}
watch(() => props.preview, stop)
onUnmounted(stop)
function replace(all, active) {
  const [first, ...steps] = all.map(({ layout, elements, caption }) => ({
    layout,
    elements,
    caption,
  }))
  diagram.value = { ...first, steps }
  index.value = active
  version.value++
}
function add() {
  const all = [...frames.value]
  const { layout, elements } = frame.value
  all.splice(index.value + 1, 0, { layout, elements: structuredCloneSafe(elements), caption: '' })
  replace(all, index.value + 1)
}
function structuredCloneSafe(elements) {
  return elements.map((e) => ({ ...e }))
}
function move(step) {
  const all = [...frames.value]
  all.splice(index.value + step, 0, all.splice(index.value, 1)[0])
  replace(all, index.value + step)
}
function remove() {
  if (!window.confirm('Remove this diagram step?')) return
  const remaining = frames.value.filter((_, i) => i !== index.value)
  replace(remaining, Math.min(index.value, remaining.length - 1))
}
</script>
<template>
  <section
    ref="stage"
    class="stack tactics"
    :class="{ expanded }"
    tabindex="-1"
    @fullscreenchange="syncScreen"
    @keydown.esc="expanded = false"
  >
    <div class="actions">
      <button class="primary" @click="toggle">
        {{ expanded ? 'Exit fullscreen' : 'Fullscreen' }}
      </button>
      <template v-if="frames.length > 1">
        <button @click="play">{{ playing ? 'Stop animation' : 'Play steps' }}</button>
        <label class="field"
          ><select aria-label="Playback speed" :disabled="playing" v-model.number="speed">
            <option value="0.5">0.5×</option>
            <option value="1">1×</option>
            <option value="2">2×</option>
          </select></label
        >
      </template>
    </div>
    <div v-if="!preview || frames.length > 1" class="actions">
      <strong class="grow">Step {{ index + 1 }} of {{ frames.length }}</strong>
      <button :disabled="playing || !index" @click="index--">Previous step</button>
      <button :disabled="playing || index === frames.length - 1" @click="index++">Next step</button>
    </div>
    <div v-if="!preview && !playing" class="actions">
      <button :disabled="frames.length >= 20" @click="add">+ Copy as next step</button>
      <template v-if="frames.length > 1">
        <button :disabled="!index" @click="move(-1)">Earlier</button>
        <button :disabled="index === frames.length - 1" @click="move(1)">Later</button>
        <button class="quiet danger" @click="remove">Remove step</button>
      </template>
    </div>
    <PitchDiagram
      v-if="playing"
      readonly
      :layout="(animated || frame).layout"
      :elements="(animated || frame).elements"
    />
    <PitchDiagram
      v-else
      :key="version + '-' + index"
      :readonly="preview"
      v-model:layout="frame.layout"
      v-model:elements="frame.elements"
    />
    <p v-if="(preview || playing) && (animated || frame).caption" class="prose">
      {{ (animated || frame).caption }}
    </p>
    <label v-if="!preview && !playing" class="field"
      >Step note<input maxlength="500" placeholder="What happens next?" v-model="frame.caption"
    /></label>
  </section>
</template>

<style scoped>
.expanded {
  position: fixed;
  inset: 0;
  z-index: 1000;
  background: #f5f7f5;
  overflow: auto;
  width: 100%;
  height: 100dvh;
  border-radius: 0;
  padding: 1rem clamp(0.7rem, 4vw, 5rem);
}
.expanded :deep(.pitch) {
  max-height: 65vh;
}
.expanded > .actions:first-child {
  position: sticky;
  top: -1rem;
  background: #f5f7f5;
  z-index: 1;
  padding-block: 0.4rem;
}
:global(body:has(.tactics.expanded)) {
  overflow: hidden;
}
</style>
