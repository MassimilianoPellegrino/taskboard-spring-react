// The ONLY place that talks to the backend: every request goes through apiFetch.
// - Adds the access token (Authorization: Bearer ...).
// - On 401 gets a new access token with the refresh cookie, ONCE for all the requests
//   that fail together (single-flight), then repeats the request.
// - Turns the error responses (ProblemDetail) into an ApiError.

import type { ProblemDetail, TokenResponse } from './types'

/**
 * The access token lives only here, in memory: not in localStorage, where an XSS could read it.
 * A reload of the page loses it: the refresh cookie gets a new one (see AuthProvider).
 */
let accessToken: string | null = null

/** The refresh in progress, shared by everyone who needs it while it runs. */
let refreshInFlight: Promise<string | null> | null = null

/** Called when the session is over (the refresh failed): the app goes back to the login page. */
let sessionExpiredListener: (() => void) | null = null

const CSRF_COOKIE = 'XSRF-TOKEN'
const CSRF_HEADER = 'X-XSRF-TOKEN'

/** An error answer of the API. */
export class ApiError extends Error {
  readonly status: number
  readonly problem: ProblemDetail | null

  constructor(status: number, problem: ProblemDetail | null) {
    super(problem?.detail ?? problem?.title ?? `Request failed with status ${status}`)
    this.name = 'ApiError'
    this.status = status
    this.problem = problem
  }

  /** The validation errors, field → message (empty if there are none). */
  get fieldErrors(): Record<string, string> {
    return this.problem?.errors ?? {}
  }
}

export function setAccessToken(token: string | null): void {
  accessToken = token
}

/**
 * Registers who must know that the session is over. Returns the function that removes it.
 */
export function onSessionExpired(listener: () => void): () => void {
  sessionExpiredListener = listener
  return () => {
    if (sessionExpiredListener === listener) {
      sessionExpiredListener = null
    }
  }
}

export interface RequestOptions {
  method?: 'GET' | 'POST' | 'PUT' | 'DELETE'
  /** Sent as JSON. */
  body?: unknown
  /** false for login and register: no token, and a 401 there means wrong credentials, not "refresh". */
  authenticated?: boolean
}

/**
 * Sends a request to the API and returns the JSON of the answer (undefined for 204).
 *
 * @throws ApiError if the answer is an error
 */
export async function apiFetch<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const authenticated = options.authenticated ?? true
  const tokenUsed = authenticated ? accessToken : null

  let response = await send(path, options, tokenUsed)

  if (response.status === 401 && authenticated) {
    // If another request has already refreshed while this one was travelling, the new token
    // is already here: use it, a second refresh is not needed.
    const newToken = accessToken !== null && accessToken !== tokenUsed ? accessToken : await refreshAccessToken()
    if (newToken === null) {
      sessionExpiredListener?.()
      throw await toApiError(response)
    }
    // Repeated once only: a second 401 is an error like any other.
    response = await send(path, options, newToken)
  }

  if (!response.ok) {
    throw await toApiError(response)
  }
  if (response.status === 204) {
    return undefined as T
  }
  return (await response.json()) as T
}

/**
 * Asks for a new access token with the refresh cookie. Returns it, or null if the session is over.
 * <p>
 * Single-flight: if a refresh is already running, returns the same promise instead of starting
 * another one. The refresh token works once (rotation): two refreshes with the same cookie would
 * look like a stolen token, and the backend would revoke the whole family.
 */
export function refreshAccessToken(): Promise<string | null> {
  if (refreshInFlight === null) {
    refreshInFlight = doRefresh().finally(() => {
      refreshInFlight = null
    })
  }
  return refreshInFlight
}

async function doRefresh(): Promise<string | null> {
  const response = await postWithRefreshCookie('/api/auth/refresh')
  if (!response.ok) {
    accessToken = null
    return null
  }
  const body = (await response.json()) as TokenResponse
  accessToken = body.accessToken
  return accessToken
}

/**
 * Sends one of the two requests authenticated by the refresh cookie (refresh, logout).
 * The browser adds the cookie by itself; we add the CSRF token, which only our page can read.
 */
export async function postWithRefreshCookie(path: string): Promise<Response> {
  return fetch(path, { method: 'POST', headers: { [CSRF_HEADER]: await csrfToken() } })
}

/** The CSRF token, from its cookie. If the cookie is not there yet, asks the backend for it. */
async function csrfToken(): Promise<string> {
  let token = readCookie(CSRF_COOKIE)
  if (token === null) {
    await fetch('/api/auth/csrf')
    token = readCookie(CSRF_COOKIE)
  }
  if (token === null) {
    throw new Error('The server did not set the CSRF cookie')
  }
  return token
}

function readCookie(name: string): string | null {
  const prefix = `${name}=`
  const cookie = document.cookie.split('; ').find((c) => c.startsWith(prefix))
  return cookie === undefined ? null : decodeURIComponent(cookie.slice(prefix.length))
}

function send(path: string, options: RequestOptions, token: string | null): Promise<Response> {
  const headers: Record<string, string> = {}
  if (options.body !== undefined) {
    headers['Content-Type'] = 'application/json'
  }
  if (token !== null) {
    headers.Authorization = `Bearer ${token}`
  }
  return fetch(path, {
    method: options.method ?? 'GET',
    headers,
    body: options.body === undefined ? undefined : JSON.stringify(options.body),
  })
}

/** Reads the ProblemDetail of an error answer. Some errors (401 from the security filters) have no body. */
async function toApiError(response: Response): Promise<ApiError> {
  const contentType = response.headers.get('Content-Type') ?? ''
  if (contentType.includes('json')) {
    return new ApiError(response.status, (await response.json()) as ProblemDetail)
  }
  return new ApiError(response.status, null)
}
