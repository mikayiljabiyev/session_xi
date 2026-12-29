import { duration, warnings } from './plans.js'

// The canvas uses the same 100 x 60 coordinate system as the editor.
// Constrain visible elements to the selected full, half or goal-end pitch.
export function pitch(frame) {
  const full = frame.layout === 'full',
    length = full ? 100 : frame.layout === 'half' ? 50 : 30
  const scale = full ? 4.95 : 6
  const offset = full ? 0 : 67
  const point = (x, y) =>
    full ? [scale * x, scale * y] : [offset + scale * y, scale * (length - x)]
  const white = '#ffffff',
    black = '#17271d'
  const marks = []
  const rect = (x, y, w, h, color) => {
    const [a, b] = point(x, y),
      [c, d] = point(x + w, y + h)
    marks.push({
      type: 'rect',
      x: Math.min(a, c),
      y: Math.min(b, d),
      w: Math.abs(c - a),
      h: Math.abs(d - b),
      color,
      lineColor: color || white,
      lineWidth: 1.5,
    })
  }
  const circle = (x, y, r, color, lineColor = white) => {
    const [cx, cy] = point(x, y)
    marks.push({
      type: 'ellipse',
      x: cx,
      y: cy,
      r1: r * scale,
      r2: r * scale,
      lineColor,
      color,
      lineWidth: 1.5,
    })
  }
  const line = (a, b, dashed = false) =>
    marks.push({
      type: 'line',
      x1: a[0],
      y1: a[1],
      x2: b[0],
      y2: b[1],
      lineColor: white,
      lineWidth: 2,
      ...(dashed ? { dash: { length: 8, space: 5 } } : {}),
    })
  const triangle = (points) =>
    marks.push({
      type: 'polyline',
      points: points.map(([x, y]) => ({ x, y })),
      closePath: true,
      color: white,
      lineColor: white,
    })
  rect(0, 0, length, 60, '#386b4a')
  rect(2, 2, full ? 96 : length - 2, 56)
  rect(2, 12, 16, 36)
  rect(2, 22, 5, 16)
  circle(13, 30, 0.4, white)
  if (full) {
    rect(82, 12, 16, 36)
    rect(93, 22, 5, 16)
    circle(87, 30, 0.4, white)
    line(point(50, 2), point(50, 58))
    circle(50, 30, 8)
  } else if (length === 50) {
    for (let i = 0; i < 32; i++) {
      const arc = (t) =>
        point(50 - 8 * Math.sin((t * Math.PI) / 32), 30 + 8 * Math.cos((t * Math.PI) / 32))
      line(arc(i), arc(i + 1))
    }
  }
  const colors = {
    blue: '#2563eb',
    white,
    yellow: '#facc15',
    purple: '#9333ea',
    charcoal: black,
    orange: '#ea580c',
  }
  for (const { x, y, dx, dy, type } of frame.elements) {
    if (type !== 'zone') continue
    const left = Math.max(0, Math.min(x, x + dx)),
      right = Math.min(length, Math.max(x, x + dx))
    const top = Math.max(0, Math.min(y, y + dy)),
      bottom = Math.min(60, Math.max(y, y + dy))
    if (right <= left || bottom <= top) continue
    rect(left, top, right - left, bottom - top, '#94bd77')
    Object.assign(marks.at(-1), { fillOpacity: 0.5, lineColor: white })
  }
  for (const { x, y, type, color, dx, dy } of frame.elements) {
    if (x < 0 || x > length || y < 0 || y > 60) continue
    if (type === 'goal' || type === 'mini-goal') {
      const size = type === 'goal' ? 1 : 0.6
      rect(x - 1.5 * size, y - 4 * size, 3 * size, 8 * size, black)
      marks.at(-1).lineColor = white
      line(point(x, y - 4 * size), point(x, y + 4 * size))
      for (const t of [-2, 0, 2])
        line(point(x - 1.5 * size, y + t * size), point(x + 1.5 * size, y + t * size))
    }
    if (type === 'player') circle(x, y, 2, colors[color] || white)
    if (type === 'ball') {
      circle(x, y, 1.2, white, black)
      circle(x, y, 0.4, black, black)
    }
    if (type === 'cone') {
      triangle([point(x, y - 2), point(x - 1.6, y + 1.5), point(x + 1.6, y + 1.5)])
      marks.at(-1).color = colors.orange
    }
    if (type.endsWith('-arrow')) {
      const a = point(x, y),
        b = point(Math.min(length, Math.max(0, x + dx)), Math.min(60, Math.max(0, y + dy)))
      line(a, b, type === 'passing-arrow')
      const angle = Math.atan2(b[1] - a[1], b[0] - a[0])
      const wing = (t) => [b[0] - 11 * Math.cos(angle + t), b[1] - 11 * Math.sin(angle + t)]
      triangle([b, wing(0.48), wing(-0.48)])
    }
  }
  return { canvas: marks }
}

function labels(frame) {
  const full = frame.layout === 'full',
    length = full ? 100 : frame.layout === 'half' ? 50 : 30
  const scale = full ? 4.95 : 6
  return frame.elements
    .filter(
      (e) => e.x <= length && (e.type === 'text' || (e.type === 'player' && e.number != null)),
    )
    .map((e) => {
      const player = e.type === 'player'
      const text = player ? String(e.number) : e.label
      const x = full ? e.x * scale : 67 + e.y * scale
      const y = (full ? e.y : length - e.x) * scale
      const width = Math.min(490, player ? 22 : text.length * 7 + 12)
      return {
        relativePosition: {
          x: Math.max(0, Math.min(495 - width, x - width / 2)),
          y: y - (full ? 60 : length) * scale - 6,
        },
        columns: [
          {
            width,
            text,
            bold: true,
            alignment: 'center',
            fontSize: player ? 9 : 10,
            color: player && ['white', 'yellow'].includes(e.color) ? '#162f26' : 'white',
            background: player ? undefined : '#17342e',
          },
        ],
      }
    })
}

export function definition(plan, credits = {}, owner = '') {
  const r = plan.requirements
  const content = [
    { text: plan.title || 'Training session', fontSize: 26, bold: true, margin: [0, 0, 0, 8] },
    {
      text: [
        owner ? '@' + owner : null,
        duration(plan) + ' min',
        r.outfieldPlayers + ' outfield',
        r.goalkeepers + ' keepers',
        r.availableMiniGoals + ' mini-goals',
      ]
        .filter(Boolean)
        .join('   /   '),
      bold: true,
      color: '#166644',
    },
    { text: plan.objective, margin: [0, 10, 0, 4] },
    ...warnings(plan).map((text) => ({ text, color: '#904b0a' })),
  ]
  plan.drills.forEach(({ drill: d, phase, durationMinutes }, index) => {
    const title = index + 1 + '. ' + d.name
    const heading = [
      {
        text: [
          phase,
          durationMinutes + ' min',
          d.hasPlayerRequirements
            ? d.minOutfieldPlayers +
              '–' +
              d.maxOutfieldPlayers +
              ' outfield, ' +
              d.minGoalkeepers +
              (d.maxGoalkeepers == null ? '+' : '–' + d.maxGoalkeepers) +
              ' keepers'
            : null,
          d.requiredMiniGoals ? d.requiredMiniGoals + ' mini-goals' : null,
        ]
          .filter(Boolean)
          .join('    /    '),
        bold: true,
        color: '#166644',
        fontSize: 10,
        margin: [0, 14, 0, 3],
      },
      { text: title, bold: true, fontSize: 17, margin: [0, 0, 0, 4] },
    ]
    if (credits[d.id])
      heading.push({ text: 'Adapted from @' + credits[d.id].coach, italics: true, fontSize: 10 })
    content.push({ unbreakable: true, stack: heading })
    if (d.instructions) content.push({ text: d.instructions, margin: [0, 4, 0, 4] })
    if (d.diagram) {
      const frames = [d.diagram, ...(d.diagram.steps || [])]
      frames.forEach((frame, i) =>
        content.push({
          unbreakable: true,
          stack: [
            {
              text: d.name + '   /   Step ' + (i + 1) + ' of ' + frames.length,
              margin: [0, 10, 0, 5],
              fontSize: 10,
              bold: true,
            },
            pitch(frame),
            ...labels(frame),
            { text: frame.caption || '', margin: [0, 5, 0, 2] },
          ],
        }),
      )
    }
  })
  return {
    info: { title: plan.title },
    pageSize: 'A4',
    pageMargins: [50, 56, 50, 50],
    defaultStyle: { fontSize: 11, color: '#16372b', lineHeight: 1.22 },
    header: {
      text: 'SESSION XI     /     TRAINING PLAN',
      bold: true,
      fontSize: 10,
      margin: [50, 24, 50, 0],
      color: '#166644',
    },
    footer: (n, count) => ({
      text: n + '  /  ' + count,
      alignment: 'right',
      fontSize: 10,
      margin: [50, 14, 50, 0],
    }),
    content,
  }
}
export async function renderPdf(plan, credits, owner) {
  const [{ default: pdf }, { default: fonts }] = await Promise.all([
    import('pdfmake/build/pdfmake.js'),
    import('pdfmake/build/vfs_fonts.js'),
  ])
  pdf.addVirtualFileSystem(fonts)
  const blob = await pdf.createPdf(definition(plan, credits, owner)).getBlob()
  return {
    url: URL.createObjectURL(blob),
    name: (plan.title || 'session').replace(/[^a-z0-9 _-]/gi, '_') + '.pdf',
  }
}
