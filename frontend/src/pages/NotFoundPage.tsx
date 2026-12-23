import { Link } from 'react-router'

export function NotFoundPage() {
  return (
    <>
      <title>Page not found · TaskBoard</title>
      <h1>Page not found</h1>
      <Link to="/">Back to your projects</Link>
    </>
  )
}
