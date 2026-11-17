import { useState } from 'react'
import { Navigate, useNavigate } from 'react-router'
import { useAuth } from '../auth'

export default function Login() {
  const { usuario, login } = useAuth()
  const navigate = useNavigate()
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState(null)
  const [enviando, setEnviando] = useState(false)

  if (usuario) {
    return <Navigate to="/inventario" replace /> // ya hay sesión
  }

  async function entrar(e) {
    e.preventDefault()
    setError(null)
    setEnviando(true)
    try {
      await login(email, password)
      navigate('/inventario', { replace: true })
    } catch (err) {
      setError(err.status === 401 ? 'Email o contraseña incorrectos' : err.message)
    } finally {
      setEnviando(false)
    }
  }

  return (
    <div className="container" style={{ maxWidth: 420 }}>
      <div className="card shadow-sm mt-5">
        <div className="card-body p-4">
          <h1 className="h3 mb-1 text-center">Reloop</h1>
          <p className="text-muted text-center mb-4">Gestión de compraventa de segunda mano</p>

          {error && <div className="alert alert-danger py-2">{error}</div>}

          <form onSubmit={entrar}>
            <div className="mb-3">
              <label htmlFor="email" className="form-label">Email</label>
              <input id="email" type="email" className="form-control" autoComplete="username"
                     value={email} onChange={e => setEmail(e.target.value)} required autoFocus />
            </div>
            <div className="mb-4">
              <label htmlFor="password" className="form-label">Contraseña</label>
              <input id="password" type="password" className="form-control" autoComplete="current-password"
                     value={password} onChange={e => setPassword(e.target.value)} required />
            </div>
            <button type="submit" className="btn btn-primary w-100" disabled={enviando}>
              {enviando ? 'Entrando…' : 'Entrar'}
            </button>
          </form>
        </div>
      </div>
    </div>
  )
}
