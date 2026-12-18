// Tests of the API client: the logic that is easy to get wrong and hard to try by hand.
// fetch is replaced by a fake backend (vi.fn) that answers according to the URL.

import { afterEach, beforeEach, describe, expect, it, vi, type Mock } from 'vitest'
import { ApiError, apiFetch, onSessionExpired, setAccessToken } from './client'

const json = (status: number, body: unknown) =>
  new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } })

const problem = (status: number, body: object) =>
  new Response(JSON.stringify({ status, ...body }), {
    status,
    headers: { 'Content-Type': 'application/problem+json' },
  })

/** A 401 of the security filters: no body. */
const unauthorized = () => new Response(null, { status: 401 })

/** The Authorization header of a call to the fake fetch. */
const authorizationOf = (call: unknown[]) => (call[1] as RequestInit).headers as Record<string, string>

let fetchMock: Mock<(path: string, init: RequestInit) => Promise<Response>>
let stopListening: () => void
let sessionExpired: Mock<() => void>

/** The calls to one URL. */
const callsTo = (path: string) => fetchMock.mock.calls.filter((call) => call[0] === path)

function deleteCookie(name: string) {
  document.cookie = `${name}=; expires=Thu, 01 Jan 1970 00:00:00 GMT; path=/`
}

beforeEach(() => {
  setAccessToken(null)
  deleteCookie('XSRF-TOKEN')
  document.cookie = 'XSRF-TOKEN=csrf-1; path=/'
  fetchMock = vi.fn()
  vi.stubGlobal('fetch', fetchMock)
  sessionExpired = vi.fn()
  stopListening = onSessionExpired(sessionExpired)
})

afterEach(() => {
  stopListening()
  vi.unstubAllGlobals()
})

describe('apiFetch', () => {
  it('sends the access token kept in memory', async () => {
    setAccessToken('access-1')
    fetchMock.mockResolvedValue(json(200, [{ id: 1, name: 'Move' }]))

    const projects = await apiFetch('/api/projects')

    expect(projects).toEqual([{ id: 1, name: 'Move' }])
    expect(authorizationOf(fetchMock.mock.calls[0]).Authorization).toBe('Bearer access-1')
  })

  it('on 401 refreshes with the CSRF header, then repeats the request with the new token', async () => {
    setAccessToken('expired')
    fetchMock.mockImplementation(async (path: string, init: RequestInit) => {
      if (path === '/api/auth/refresh') return json(200, { accessToken: 'access-2', tokenType: 'Bearer', expiresIn: 900 })
      const auth = (init.headers as Record<string, string>).Authorization
      return auth === 'Bearer access-2' ? json(200, { id: 7 }) : unauthorized()
    })

    const task = await apiFetch('/api/tasks/7')

    expect(task).toEqual({ id: 7 })
    const [refresh] = callsTo('/api/auth/refresh')
    expect(refresh[1]).toMatchObject({ method: 'POST', headers: { 'X-XSRF-TOKEN': 'csrf-1' } })
    expect(callsTo('/api/tasks/7')).toHaveLength(2)
  })

  it('refreshes ONCE when many requests get 401 together (single-flight)', async () => {
    setAccessToken('expired')
    // The refresh answers only when we say so: meanwhile, all three requests have their 401.
    let answerRefresh!: () => void
    const refreshAnswered = new Promise<void>((resolve) => (answerRefresh = resolve))
    fetchMock.mockImplementation(async (path: string, init: RequestInit) => {
      if (path === '/api/auth/refresh') {
        await refreshAnswered
        return json(200, { accessToken: 'access-2', tokenType: 'Bearer', expiresIn: 900 })
      }
      const auth = (init.headers as Record<string, string>).Authorization
      return auth === 'Bearer access-2' ? json(200, { path }) : unauthorized()
    })

    const requests = Promise.all([apiFetch('/api/projects'), apiFetch('/api/tasks'), apiFetch('/api/auth/me')])
    await vi.waitFor(() => expect(callsTo('/api/auth/refresh')).toHaveLength(1))
    answerRefresh()

    expect(await requests).toEqual([{ path: '/api/projects' }, { path: '/api/tasks' }, { path: '/api/auth/me' }])
    expect(callsTo('/api/auth/refresh')).toHaveLength(1)
  })

  it('when the refresh fails, the session is over: listener called and 401 thrown', async () => {
    setAccessToken('expired')
    fetchMock.mockImplementation(async (path: string) =>
      path === '/api/auth/refresh' ? problem(401, { detail: 'Invalid refresh token' }) : unauthorized(),
    )

    const error = await apiFetch('/api/projects').catch((e: unknown) => e)

    expect(error).toBeInstanceOf(ApiError)
    expect((error as ApiError).status).toBe(401)
    expect(sessionExpired).toHaveBeenCalledOnce()
    // the old token is forgotten: the next request does not send it
    fetchMock.mockResolvedValue(json(200, []))
    await apiFetch('/api/projects', { authenticated: false })
    expect(authorizationOf(fetchMock.mock.calls.at(-1)!).Authorization).toBeUndefined()
  })

  it('asks for the CSRF cookie when the browser does not have it yet', async () => {
    deleteCookie('XSRF-TOKEN')
    setAccessToken('expired')
    fetchMock.mockImplementation(async (path: string, init: RequestInit) => {
      if (path === '/api/auth/csrf') {
        document.cookie = 'XSRF-TOKEN=csrf-from-server; path=/'
        return new Response(null, { status: 204 })
      }
      if (path === '/api/auth/refresh') return json(200, { accessToken: 'access-2', tokenType: 'Bearer', expiresIn: 900 })
      const auth = (init.headers as Record<string, string>).Authorization
      return auth === 'Bearer access-2' ? json(200, {}) : unauthorized()
    })

    await apiFetch('/api/projects')

    expect(callsTo('/api/auth/csrf')).toHaveLength(1)
    expect(callsTo('/api/auth/refresh')[0][1]).toMatchObject({ headers: { 'X-XSRF-TOKEN': 'csrf-from-server' } })
  })

  it('does not refresh for requests without a token: a 401 at login means wrong credentials', async () => {
    fetchMock.mockResolvedValue(problem(401, { detail: 'Invalid username or password' }))

    const error = await apiFetch('/api/auth/login', {
      method: 'POST',
      body: { username: 'alice', password: 'wrong-password' },
      authenticated: false,
    }).catch((e: unknown) => e)

    expect((error as ApiError).message).toBe('Invalid username or password')
    expect(callsTo('/api/auth/refresh')).toHaveLength(0)
    expect(sessionExpired).not.toHaveBeenCalled()
  })

  it('turns a 400 ProblemDetail into an ApiError with the errors of each field', async () => {
    setAccessToken('access-1')
    fetchMock.mockResolvedValue(
      problem(400, { detail: 'Invalid request content.', errors: { name: 'Name is required' } }),
    )

    const error = await apiFetch('/api/projects', { method: 'POST', body: { name: '' } }).catch((e: unknown) => e)

    expect(error).toBeInstanceOf(ApiError)
    expect((error as ApiError).fieldErrors).toEqual({ name: 'Name is required' })
    expect(fetchMock.mock.calls[0][1]).toMatchObject({
      method: 'POST',
      body: '{"name":""}',
      headers: { 'Content-Type': 'application/json' },
    })
  })

  it('returns undefined for 204 No Content', async () => {
    setAccessToken('access-1')
    fetchMock.mockResolvedValue(new Response(null, { status: 204 }))

    await expect(apiFetch('/api/tasks/7', { method: 'DELETE' })).resolves.toBeUndefined()
  })
})
