<script setup>
import { ref, computed } from 'vue'

// component inputs and events
const props = defineProps({ 
    layout: { type: String, required: true }, 
    elements: { type: Array, required: true }
})

const emit = defineEmits(['update:layout', 'update:elements'])


// editor state
const activeTool = ref('player')
const selectedPlayerColor = ref('blue')
const selectedElementId = ref(null)
const dragState = ref(null)
const placementHistory = ref([])

// SVG element reference
const pitchGroup = ref(null)

// pitch layout
const pitchViewBox = computed(() => {
    if (props.layout == "full") {
        return '0 0 100 60'
    } else if (props.layout == "half") {
        return '0 0 60 50'
    } else if (props.layout == "goal-end") {
        return '0 0 60 30'
    }
})

const pitchTransform = computed (() => {
    if (props.layout == "full") {
        return ''
    } else if (props.layout == "half") {
        return 'translate(0 50) rotate(-90)'
    } else if (props.layout == "goal-end") {
        return 'translate(0 30) rotate(-90)'
    }
})

// coordinate conversion
// convert screen pixles into pitch coordinates, accounting for scaling and rotation
const getPitchPoint = (event) => {
    if (!pitchGroup.value) return null
    const matrix = pitchGroup.value.getScreenCTM() // transformation matrix describing how the SVG group's coordinates map onto the screen
    if (!matrix) return null // if the browser can't provide the transformation, stop the function
    const point = new DOMPoint(event.clientX, event.clientY).matrixTransform(matrix.inverse()) // object representing the click's position
    return point
}

// placement and selection
const addPlayer = (event) => {
    const point = getPitchPoint(event)
    if (!point) return
    let maxX = 100
    if (props.layout == 'half') {
        maxX = 50
    } else if (props.layout == 'goal-end') {
        maxX = 30
    }
    if (
        point.x < 0 ||
        point.x > maxX ||
        point.y < 0 ||
        point.y > 60) return
    
    const player = {
        id: crypto.randomUUID(),
        type: 'player',
        x: point.x,
        y: point.y,
        color: selectedPlayerColor.value
    }
    placementHistory.value.push([...props.elements])
    emit('update:elements', [...props.elements, player])
}

const selectElement = (id) => {
    if (activeTool.value !== 'select') return
    selectedElementId.value = id
}

const handlePitchClick = (event) => {
    if (activeTool.value == 'player') {
        addPlayer(event)
    } else {
        selectedElementId.value = null
    }
}

// dragging
const startDrag = (event, element) => {
    if (activeTool.value !== 'select') return
    if (!event.isPrimary || event.button !== 0) return // ignore non-primary pointers and buttons other than the main button
    const point = getPitchPoint(event)
    if (!point) return
    selectedElementId.value = element.id
    // preserve the grab position so the marker doesn't jump under the pointer
    dragState.value = {
        id: element.id, 
        pointerId: event.pointerId, 
        offsetX: point.x - element.x, 
        offsetY: point.y - element.y
    }
    // keep receiving pointer events when the pointer leaves the marker
    event.currentTarget.setPointerCapture(event.pointerId)
}

const dragElement = (event) => {
    if (dragState.value == null) return
    if (event.pointerId !== dragState.value.pointerId) return
    const point = getPitchPoint(event)
    if (point == null) return
    const x = point.x - dragState.value.offsetX
    const y = point.y - dragState.value.offsetY
    
    let maxX = 100
    if (props.layout == 'half') {
        maxX = 50
    } else if (props.layout == 'goal-end') {
        maxX = 30
    }

    const boundedX = Math.max(0, Math.min(maxX, x))
    const boundedY = Math.max(0, Math.min(60, y))

    // replace the moved element without mutating objects held in undo history
    const elements = props.elements.map((element) => {
        if (element.id !== dragState.value.id) return element
        return { ...element, x: boundedX, y: boundedY }
    })

    emit('update:elements', elements)
}

const endDrag = (event) => {
    if (dragState.value == null) return
    if (event.pointerId == dragState.value.pointerId) {
        dragState.value = null
    }
}

// undo
const undoPlacement = () => {
    if (placementHistory.value.length == 0) return
    const previousElements = placementHistory.value.pop()
    selectedElementId.value = null
    emit('update:elements', previousElements)
}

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
        <label class="field">Tool
        <select v-model="activeTool">
            <option value="player">Player</option>
            <option value="select">Select</option>
        </select>
    </label>
    <svg class="pitch" :viewBox="pitchViewBox" role="img" aria-label="Football pitch diagram" @click="handlePitchClick">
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

            <circle
                class="player-marker"
                :cx="element.x"
                :cy="element.y"
                r="2" 
                :key="element.id"
                v-for="element in props.elements" 
                :fill="'var(--color-player-' + element.color + ')'" 
                :stroke-width="selectedElementId === element.id ? 1 : 0.4" stroke="white" 
                @click.stop="selectElement(element.id)"
                @pointerdown.stop="startDrag($event, element)"
                @pointermove="dragElement"
                @pointerup="endDrag"
                @pointercancel="endDrag"
                @lostpointercapture="endDrag"
            ></circle>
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

.player-marker {
    /* handle marker drags ourselves instead of starting touch scrolling */
    touch-action: none;
}
</style>