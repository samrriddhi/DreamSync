import { test, before, after, beforeEach } from 'node:test'
import assert from 'node:assert/strict'
import { createServer } from 'vite'

let server, client
const storage = new Map()
before(async () => {
  globalThis.localStorage = {
    getItem: key => storage.get(key) ?? null,
    setItem: (key, value) => storage.set(key, String(value)),
    removeItem: key => storage.delete(key),
  }
  server = await createServer({ configFile: false, server: { middlewareMode: true }, appType: 'custom' })
  client = await server.ssrLoadModule('/src/api.ts')
})
after(async () => { await server?.close(); delete globalThis.localStorage })
beforeEach(() => { storage.clear() })

function respond(data, inspect = () => {}) {
  client.api.defaults.adapter = async config => {
    inspect(config)
    return { data, status: 200, statusText: 'OK', headers: {}, config }
  }
}

test('protected requests attach the stored access token', async () => {
  storage.set('dreamsync_access_token', 'test-token')
  respond([], config => assert.equal(config.headers.get('Authorization'), 'Bearer test-token'))
  assert.deepEqual(await client.getTasks(), [])
})

test('public login does not attach stale access token and stores new tokens', async () => {
  storage.set('dreamsync_access_token', 'stale')
  respond({ accessToken: 'new-access', refreshToken: 'new-refresh' }, config => {
    assert.equal(config.url, '/auth/login')
    assert.equal(config.headers.has('Authorization'), false)
  })
  await client.login('test@example.com', 'password')
  assert.equal(storage.get('dreamsync_access_token'), 'new-access')
  assert.equal(storage.get('dreamsync_refresh_token'), 'new-refresh')
})

test('logout clears local tokens and sends refresh token to server', async () => {
  storage.set('dreamsync_access_token', 'access')
  storage.set('dreamsync_refresh_token', 'refresh')
  let resolveRequest
  const request = new Promise(resolve => { resolveRequest = resolve })
  respond({}, config => resolveRequest(config))
  client.logout()
  assert.equal(storage.has('dreamsync_access_token'), false)
  assert.equal(storage.has('dreamsync_refresh_token'), false)
  const config = await request
  assert.equal(config.url, '/auth/logout')
  assert.deepEqual(JSON.parse(config.data), { refreshToken: 'refresh' })
})
