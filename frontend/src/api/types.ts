// The shapes of the JSON exchanged with the backend: the same fields as the Java records.

/** POST /api/auth/login and /api/auth/refresh. The refresh token is not here: it is an HttpOnly cookie. */
export interface TokenResponse {
  accessToken: string
  tokenType: string
  expiresIn: number
}

/** UserResponse */
export interface User {
  id: number
  username: string
  role: 'USER' | 'ADMIN'
}

/** ProjectResponse */
export interface Project {
  id: number
  name: string
}

/** TaskResponse */
export interface Task {
  id: number
  title: string
  completed: boolean
  project: Project
}

/** Spring Data's PagedModel: the items of one page, and where that page is. */
export interface Page<T> {
  content: T[]
  page: {
    size: number
    /** Starts from 0. */
    number: number
    totalElements: number
    totalPages: number
  }
}

/** The body of every error of our API (RFC 9457), with the "errors" map added for 400. */
export interface ProblemDetail {
  type?: string
  title?: string
  status: number
  detail?: string
  instance?: string
  /** Field → message, only when the body did not pass validation. */
  errors?: Record<string, string>
}
