// Bind requests from this tab to the last account it actually loaded.
let coach
export async function api(path, method = 'GET', body, options = {}) {
  const identifies = ['me', 'register', 'login'].includes(path)
  const binding = coach && !identifies ? { 'X-XI-Coach': coach } : {}
  const response = await fetch('/api/' + path, {
    ...options,
    method,
    headers: { ...binding, 'Content-Type': 'application/json', 'X-Session-XI': '1' },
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
  const result = text ? JSON.parse(text) : null
  if (identifies) coach = result
  if (path === 'logout') coach = null
  return result
}
