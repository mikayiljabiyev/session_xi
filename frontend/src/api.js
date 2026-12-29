export async function api(path, method = 'GET', body, options = {}) {
  const response = await fetch('/api/' + path, {
    ...options,
    method,
    headers: { 'Content-Type': 'application/json', 'X-Session-XI': '1' },
    ...(method === 'GET' ? {} : { body: JSON.stringify(body) }),
  })
  const text = await response.text()
  if (!response.ok) {
    let message = text
    try {
      message = JSON.parse(text).title || text
    } catch {
      /* plain text */
    }
    throw Object.assign(new Error(message || 'Request failed. Try again.'), {
      status: response.status,
    })
  }
  return text ? JSON.parse(text) : null
}
