import { Link } from 'react-router'

export function NotFoundPage() {
  return (
    <>
      <h1 className="h3">Page not found</h1>
      <Link to="/">Back to your projects</Link>
    </>
  )
}
