import { Link } from 'react-router'

export function Brand() {
  return (
    <Link to="/" className="brand">
      <img src="/favicon.svg" alt="" />
      TaskBoard
    </Link>
  )
}
