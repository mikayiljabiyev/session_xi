<script setup>
import { ref, computed } from 'vue'

// component inputs and events
const props = defineProps({ 
    readonly: Boolean,
    layout: { type: String, required: true }, 
    elements: { type: Array, required: true }
})

const emit = defineEmits(['update:layout', 'update:elements'])


// editor state
const activeTool = ref('player')
const selectedPlayerColor = ref('blue')
const selectedElementId = ref(null)
const dragState = ref(null)
const undoHistory = ref([])
const redoHistory = ref([])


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
    return '0 0 100 60'
})

const pitchTransform = computed (() => {
    if (props.layout == "full") {
        return ''
    } else if (props.layout == "half") {
        return 'translate(0 50) rotate(-90)'
    } else if (props.layout == "goal-end") {
        return 'translate(0 30) rotate(-90)'
    }
    return ''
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
const addElement = (event) => {
    let color = 'white'
    if (activeTool.value == 'player') {
        color = selectedPlayerColor.value
    } else if (activeTool.value == 'cone') {
        color = 'orange'
    }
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
        point.y > 60
    ) return
    
    const element = {
        id: crypto.randomUUID(),
        type: activeTool.value,
        x: point.x,
        y: point.y,
        color: color
    }
    undoHistory.value.push(captureDiagram())
    redoHistory.value = []
    emit('update:elements', [...props.elements, element])
}

const selectElement = (id) => {
    if (activeTool.value !== 'select') return
    selectedElementId.value = id
}

const deleteSelectedElement = () => {
    if (dragState.value !== null || selectedElementId.value == null) return
    const remainingElements = props.elements.filter(
        element => element.id !== selectedElementId.value // keep every element whose condition returns true except the selected one
    )
    if (remainingElements.length == props.elements.length) return
    undoHistory.value.push(captureDiagram())
    redoHistory.value = []
    emit('update:elements', remainingElements)
    selectedElementId.value = null
}

const handlePitchClick = (event) => {
    if (activeTool.value == 'player' || activeTool.value == 'cone' || activeTool.value == 'ball') {
        addElement(event)
    } else if (activeTool.value == 'passing-arrow' || activeTool.value == 'movement-arrow') {
        handleArrowClick(event)
    } else {
        selectedElementId.value = null
    }
}

const handleElementClick = (event, element) => {
    if (isArrowTool.value) {
        handleArrowClick(event)
    } else {
        selectElement(element.id)
    }
}

// arrows
const arrowStart = ref(null)
const arrowPreviewPoint = ref(null)

const handleArrowClick = (event) => {
    if (dragState.value !== null) return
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
        point.y > 60
    ) return
    if (arrowStart.value == null) {
        arrowStart.value = { x: point.x, y: point.y }
        arrowPreviewPoint.value = { x: point.x, y: point.y }
        return
    }
    const dx = point.x - arrowStart.value.x
    const dy = point.y - arrowStart.value.y
    if (Math.hypot(dx, dy) < 1) return // reject an arrow shorter than one pitch unit
    const arrow = {id: crypto.randomUUID(), type: activeTool.value, x: arrowStart.value.x, y: arrowStart.value.y, dx: dx, dy: dy, color: 'white'}
    undoHistory.value.push(captureDiagram())
    redoHistory.value = []
    emit('update:elements', [...props.elements, arrow])
    cancelArrow()
}

const cancelArrow = () => {
    arrowStart.value = null
    arrowPreviewPoint.value = null
}

const getArrowAngle = (element) => {
    return Math.atan2(element.dy, element.dx) * 180 / Math.PI // direction from the arrow's displacement in degrees
}

const isArrowTool = computed(() => {
    return activeTool.value == 'movement-arrow' || activeTool.value == 'passing-arrow'
})

const updateArrowPreview = (event) => {
    if (!isArrowTool.value || arrowStart.value === null) return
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
        point.y > 60
    ) {
        arrowPreviewPoint.value = null
        return
    } else {
        arrowPreviewPoint.value = {x: point.x, y: point.y}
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
        offsetY: point.y - element.y,
        beforeDiagram: captureDiagram(), // the complete diagram before moving
        startX: element.x, // original horizontal position
        startY: element.y // original vertical position
    }
    // keep receiving pointer events when the pointer leaves the marker
    event.currentTarget.setPointerCapture(event.pointerId)
}

const dragElement = (event) => {
    if (dragState.value == null) return
    if (event.pointerId !== dragState.value.pointerId) return
    const draggedElement = props.elements.find(
        element => element.id === dragState.value.id // find the dragged element using its id
    )
    if (!draggedElement) return

    const dx = draggedElement.dx ?? 0
    const dy = draggedElement.dy ?? 0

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

    const minStartX = Math.max(0, -dx)
    const maxStartX = Math.min(maxX, maxX - dx)
    const minStartY = Math.max(0, -dy)
    const maxStartY = Math.min(60, 60 - dy)

    if (minStartX > maxStartX || minStartY > maxStartY) return

    const boundedX = Math.max(minStartX, Math.min(maxStartX, x))
    const boundedY = Math.max(minStartY, Math.min(maxStartY, y))

    // replace the moved element without mutating objects held in undo history
    const elements = props.elements.map((element) => {
        if (element.id !== dragState.value.id) return element
        return { ...element, x: boundedX, y: boundedY }
    })

    emit('update:elements', elements)
}

const endDrag = (event) => {
    if (dragState.value == null || dragState.value.pointerId !== event.pointerId) return
    const movedElement = props.elements.find(
        element => element.id === dragState.value.id // check each element and return the first matching one; if there's no match, return undefined
    )
    if (movedElement) {
        if (movedElement.x !== dragState.value.startX || movedElement.y !== dragState.value.startY) {
            undoHistory.value.push(dragState.value.beforeDiagram)
            redoHistory.value = []
        }
    }
    dragState.value = null
}

// history
const captureDiagram = () => {
    return {layout: props.layout, elements: props.elements.map(element => ({ ...element }))}
}

const restoreDiagram = (snapshot) => {
    cancelArrow()
    emit('update:layout', snapshot.layout)
    emit('update:elements', snapshot.elements.map(element => ({ ...element })))
    selectedElementId.value = null
}

const changeLayout = (layout) => {
    if (dragState.value !== null || layout === props.layout) return
    cancelArrow()
    undoHistory.value.push(captureDiagram())
    redoHistory.value = []
    selectedElementId.value = null
    emit('update:layout', layout)
}

// undo
const undoEdit = () => {
    if (undoHistory.value.length == 0 || dragState.value !== null) return
    redoHistory.value.push(captureDiagram())
    const previousDiagram = undoHistory.value.pop()
    restoreDiagram(previousDiagram)

}

// redo
const redoEdit = () => {
    if (redoHistory.value.length == 0 || dragState.value !== null) return
    undoHistory.value.push(captureDiagram())
    const previousDiagram = redoHistory.value.pop()
    restoreDiagram(previousDiagram)

}

</script>

<template>
    <div v-if="!readonly" class="tools">
    <label class="field">Pitch layout    
        <select :value="props.layout" @change="changeLayout($event.target.value)" :disabled="dragState !== null">
            <option value="full">Full pitch</option>
            <option value="half">Half pitch</option>
            <option value="goal-end">Goal end</option>
        </select>
    </label>
    <label class="field">Player color
        <select v-model="selectedPlayerColor">
            <option value="blue">Blue</option>
            <option value="yellow">Yellow</option>
            <option value="purple">Purple</option>
            <option value="white">White</option>
            <option value="charcoal">Charcoal</option>
        </select>
    </label>
        <label class="field">Tool
        <select v-model="activeTool" @change="cancelArrow()">
            <option value="player">Player</option>
            <option value="cone">Cone</option>
            <option value="ball">Ball</option>
            <option value="movement-arrow">Movement arrow</option>
            <option value="passing-arrow">Passing arrow</option>
            <option value="select">Select</option>
        </select>
    </label>
    <div v-if="isArrowTool" role="status">
        <p v-if="!arrowStart">Click the pitch to choose where the arrow starts.</p>
        <p v-else>Now click where the arrow should end, or choose Cancel arrow.</p>
    </div>
    
    </div>
    <svg
        class="pitch" 
        :class="{ static: readonly }"
        :viewBox="pitchViewBox" 
        role="img" 
        aria-label="Football pitch diagram" 
        @click="handlePitchClick"
        @pointermove="updateArrowPreview"
        @pointerleave="arrowPreviewPoint = null"
        >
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
            <g
                :transform="'translate(' + element.x + ' ' + element.y + ')'"
                :key="element.id"
                v-for="element in props.elements"
                @click.stop="handleElementClick($event, element)"
                @pointerdown.stop="startDrag($event, element)"
                @pointermove="dragElement"
                @pointerup="endDrag"
                @pointercancel="endDrag"
                @lostpointercapture="endDrag"
                class="diagram-element">
                <circle
                    v-if="element.type === 'player'"
                    cx="0"
                    cy="0"
                    r="2" 
                    :fill="'var(--color-player-' + element.color + ')'" 
                    :stroke-width="selectedElementId === element.id ? 1 : 0.4"
                    stroke="white" 
                ></circle>
                <polygon
                    v-else-if="element.type === 'cone'"
                    points="0, -2 -1.6,1.5 1.6,1.5"
                    fill="var(--color-cone)"
                    :stroke-width="selectedElementId === element.id ? 1 : 0.4"
                    stroke="white"
                ></polygon>
                <g v-else-if="element.type === 'ball'">
                    <circle
                        cx="0"
                        cy="0"
                        r="1.2"
                        fill="var(--color-ball)"
                        stroke="var(--color-ball-detail)"
                        :stroke-width="selectedElementId === element.id ? 0.6 : 0.3"
                    ></circle>
                    <circle
                        cx="0"
                        cy="0"
                        r="0.4"
                        fill="var(--color-ball-detail)"
                    ></circle>
                </g>
                <g
                    v-else-if="element.type === 'movement-arrow' || element.type === 'passing-arrow'"
                >
                    <line
                        x1="0"
                        y1="0" 
                        :x2="element.dx" 
                        :y2="element.dy" 
                        stroke="var(--color-arrow)" 
                        :stroke-width="selectedElementId === element.id ? 1 : 0.5"
                        :stroke-dasharray="element.type === 'passing-arrow' ? '2 1' : 'none'"
                    ></line>
                    <polygon
                        points="0,0 -2,-1 -2,1"
                        fill="var(--color-arrow)"
                        :transform="'translate(' + element.dx + ' ' + element.dy + ') rotate(' + getArrowAngle(element) + ')'"
                    ></polygon>
                </g>
            </g>
            <g v-if="arrowStart" pointer-events="none">
                <circle
                    :cx="arrowStart.x"
                    :cy="arrowStart.y"
                    r="0.7"
                    fill="var(--color-arrow)"
                ></circle>
                <line
                    v-if="arrowPreviewPoint"
                    :x1="arrowStart.x"
                    :y1="arrowStart.y"
                    :x2="arrowPreviewPoint.x"
                    :y2="arrowPreviewPoint.y"
                    stroke="var(--color-arrow)"
                    stroke-width="0.5"
                    opacity="0.6"
                    :stroke-dasharray="activeTool === 'passing-arrow' ? '2 1' : 'none'"
                ></line>
            </g>
        </g>

    </svg>
    <div v-if="!readonly" class="actions">
    <button type="button" class="button" @click="undoEdit()" :disabled="undoHistory.length === 0 || dragState !== null">Undo</button>
    <button type="button" class="button" @click="redoEdit()" :disabled="redoHistory.length === 0 || dragState !== null">Redo</button>
    <button type="button" class="button" @click="deleteSelectedElement()" :disabled="selectedElementId === null || dragState !== null">Delete selected</button>
    <button type="button" class="button" @click="cancelArrow()" v-if="arrowStart">Cancel arrow</button>
    </div>
</template>

<style scoped>
.static { pointer-events: none; }
.tools { display: grid; gap: .75rem; grid-template-columns: repeat(auto-fit,minmax(9rem,1fr)); }
.tools div { grid-column: 1/-1; }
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

.diagram-element {
    /* handle marker drags ourselves instead of starting touch scrolling */
    touch-action: none;
}
</style>