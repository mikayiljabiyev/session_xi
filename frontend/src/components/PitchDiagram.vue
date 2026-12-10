<script setup>
import { ref, computed } from 'vue'

const selectedPlayerColor = ref('blue')

const props = defineProps({ layout: { type: String, required: true }, elements: { type: Array, required: true }})

const emit = defineEmits(['update:layout', 'update:elements'])

const pitchGroup = ref(null)

const placementHistory = ref([])

const pitchViewBox = computed(() => {
    if (props.layout == "full") {
        return '0 0 100 60'
    } else if (props.layout == "half") {
        return '0 0 60 50'
    } else if (props.layout == "goal-end") {
        return '0 0 60 30'
    }
})

const addPlayer = (event) => {
    const matrix = pitchGroup.value.getScreenCTM() // transformation matrix describing how the SVG group's coordinates map onto the screen
    if (!matrix) return // if the browser can't provide the transformation, stop the function
    const point = new DOMPoint(event.clientX, event.clientY).matrixTransform(matrix.inverse()) // object representing the click's position
    let maxX = 100
    if (props.layout == 'half') {
        maxX = 50
    } else if (props.layout == 'goal-end') {
        maxX = 30
    }
    if (point.x < 0 || point.x > maxX || point.y < 0 || point.y > 60) return
    const player = {id: crypto.randomUUID(), type: 'player', x: point.x, y: point.y, color: selectedPlayerColor.value}
    placementHistory.value.push([...props.elements])
    emit('update:elements', [...props.elements, player])
}

const undoPlacement = () => {
    if (placementHistory.value.length == 0) return
    const previousElements = placementHistory.value.pop()
    emit('update:elements', previousElements)
}

const pitchTransform = computed (() => {
    if (props.layout == "full") {
        return ''
    } else if (props.layout == "half") {
        return 'translate(0 50) rotate(-90)'
    } else if (props.layout == "goal-end") {
        return 'translate(0 30) rotate(-90)'
    }
})
</script>

<template>
    <label class="field">Pitch layout    
        <select :value="props.layout" @change="emit('update:layout', $event.target.value)">
            <option value="full">Full pitch</option>
            <option value="half">Half pitch</option>
            <option value="goal-end">Goal end</option>
        </select>
    </label>
    <label class="field">Player color
        <select v-model="selectedPlayerColor">
            <option value="blue">Blue</option>
            <option value="orange">Orange</option>
            <option value="yellow">Yellow</option>
            <option value="purple">Purple</option>
            <option value="white">White</option>
            <option value="charcoal">Charcoal</option>
        </select>
    </label>
    <svg class="pitch" :viewBox="pitchViewBox" role="img" aria-label="Football pitch diagram" @click="addPlayer">
        <g ref="pitchGroup" :transform="pitchTransform">
            <rect class="pitch-surface" x="0" y="0" width="100" height="60"></rect>
            <rect class="pitch-marking" x="2" y="2" width="96" height="56"></rect>

            <line class="pitch-marking" x1="50" y1="2" x2 = "50" y2 = "58"></line>
            <circle class="pitch-marking" cx="50" cy="30" r="8"></circle>

            <rect class="pitch-marking" x="2" y="12" width="16" height="36"></rect>
            <rect class="pitch-marking" x="2" y="22" width="5" height="16"></rect>
            <circle class="pitch-spot" cx="13" cy="30" r="0.4"></circle>
            
            <rect class="pitch-marking" x="82" y="12" width="16" height="36"></rect>
            <rect class="pitch-marking" x="93" y="22" width="5" height="16"></rect>
            <circle class="pitch-spot" cx="87" cy="30" r="0.4"></circle>

            <circle :cx="element.x" :cy="element.y" r="2" :key="element.id" v-for="element in props.elements" :fill="'var(--color-player-' + element.color + ')'" stroke-width="0.4" stroke="white"></circle>
        </g>
    </svg>
    <button type="button" class="button" @click="undoPlacement()" :disabled="placementHistory.length === 0">Undo placement</button>
</template>

<style scoped>
.pitch {
    display: block;
    width: 100%;
    max-height: 32rem;
    cursor: crosshair;
}

.pitch-surface {
    fill: var(--color-pitch);
}

.pitch-marking {
    fill: none;
    stroke: var(--color-pitch-marking);
    stroke-width: 0.5;
}

.pitch-spot{
    fill: var(--color-pitch-marking);
}
</style>