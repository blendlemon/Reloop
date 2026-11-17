import { createContext, useContext, useState } from 'react'
import { Navigate, Outlet } from 'react-router'
import { api } from './api'

const AuthContext = createContext(null)

// El token va en sessionStorage: se borra al cerrar la pestaña.
// Mejora para la memoria: cookie HttpOnly, que protege mejor frente a XSS.
export function AuthProvider({ children }) {
  const [usuario, setUsuario] = useState(() =>
    JSON.parse(sessionStorage.getItem('usuario') ?? 'null'))

  async function login(email, password) {
    const r = await api('/auth/login', { method: 'POST', body: { email, password } })
    sessionStorage.setItem('token', r.token)
    sessionStorage.setItem('usuario', JSON.stringify({ nombre: r.nombre, rol: r.rol }))
    setUsuario({ nombre: r.nombre, rol: r.rol })
  }

  function logout() {
    sessionStorage.clear()
    setUsuario(null)
  }

  return <AuthContext.Provider value={{ usuario, login, logout }}>{children}</AuthContext.Provider>
}

// eslint-disable-next-line react-refresh/only-export-components
export const useAuth = () => useContext(AuthContext)

// Sin sesión, cualquier ruta protegida lleva a /login
export function RutaProtegida() {
  const { usuario } = useAuth()
  return usuario ? <Outlet /> : <Navigate to="/login" replace />
}
