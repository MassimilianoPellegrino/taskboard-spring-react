import { ApiError } from '../api/client'

/** A message for the user, from any error thrown by the API calls. */
export function errorMessage(error: unknown): string {
  if (error instanceof ApiError) {
    return error.message
  }
  return 'The server cannot be reached. Try again in a moment.'
}

/** The validation errors of a 400, field → message. */
export function fieldErrors(error: unknown): Record<string, string> {
  return error instanceof ApiError ? error.fieldErrors : {}
}
