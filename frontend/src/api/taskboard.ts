// One function for each endpoint of the backend. The components call these, never fetch.

import { apiFetch, postWithRefreshCookie, setAccessToken } from './client'
import type { Page, Project, Task, TokenResponse, User } from './types'

export const PAGE_SIZE = 10

export function register(username: string, password: string): Promise<User> {
  return apiFetch<User>('/api/auth/register', {
    method: 'POST',
    body: { username, password },
    authenticated: false,
  })
}

/** Logs in: keeps the access token in memory; the refresh token arrives as a cookie. */
export async function login(username: string, password: string): Promise<void> {
  const tokens = await apiFetch<TokenResponse>('/api/auth/login', {
    method: 'POST',
    body: { username, password },
    authenticated: false,
  })
  setAccessToken(tokens.accessToken)
}

/** Logs out: the backend revokes the refresh token and deletes its cookie; we forget the access token. */
export async function logout(): Promise<void> {
  try {
    await postWithRefreshCookie('/api/auth/logout')
  } finally {
    setAccessToken(null)
  }
}

export function getMe(): Promise<User> {
  return apiFetch<User>('/api/auth/me')
}

export function getProjects(): Promise<Project[]> {
  return apiFetch<Project[]>('/api/projects')
}

export function getProject(id: number): Promise<Project> {
  return apiFetch<Project>(`/api/projects/${id}`)
}

export function createProject(name: string): Promise<Project> {
  return apiFetch<Project>('/api/projects', { method: 'POST', body: { name } })
}

/** Deletes a project and all its tasks. */
export function deleteProject(id: number): Promise<void> {
  return apiFetch<void>(`/api/projects/${id}`, { method: 'DELETE' })
}

/** One page of the tasks of a project, ordered by id. pageNumber starts from 0. */
export function getProjectTasks(projectId: number, pageNumber: number): Promise<Page<Task>> {
  const query = new URLSearchParams({ page: String(pageNumber), size: String(PAGE_SIZE), sort: 'id' })
  return apiFetch<Page<Task>>(`/api/projects/${projectId}/tasks?${query}`)
}

export function createTask(title: string, projectId: number): Promise<Task> {
  return apiFetch<Task>('/api/tasks', { method: 'POST', body: { title, projectId } })
}

export function completeTask(id: number): Promise<Task> {
  return apiFetch<Task>(`/api/tasks/${id}/complete`, { method: 'POST' })
}

export function deleteTask(id: number): Promise<void> {
  return apiFetch<void>(`/api/tasks/${id}`, { method: 'DELETE' })
}
