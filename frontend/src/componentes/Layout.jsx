import { useState } from 'react'
import { NavLink, Outlet, useNavigate } from 'react-router'
import { useAuth } from '../auth'

// Enlaces de la barra. «exacto»: solo se marca en esa ruta (/ventas no se marca en /ventas/nueva)
const ENLACES = [
  { a: '/inventario', texto: 'Inventario' },
  { a: '/compras/nueva', texto: 'Nueva compra' },
  { a: '/ventas/nueva', texto: 'Nueva venta' },
  { a: '/ventas', texto: 'Ventas', exacto: true },
  { a: '/libro', texto: 'Libro registro' },
  { a: '/compras', texto: 'Compras', exacto: true },
  { a: '/vendedores', texto: 'Vendedores' },
  { a: '/estadisticas', texto: 'Estadísticas', soloAdmin: true },
  { a: '/usuarios', texto: 'Usuarios', soloAdmin: true },
]

export default function Layout() {
  const { usuario, logout } = useAuth()
  const navigate = useNavigate()
  const [menuAbierto, setMenuAbierto] = useState(false) // menú plegado en pantallas pequeñas

  function salir() {
    logout()
    navigate('/login', { replace: true })
  }

  return (
    <>
      <nav className="navbar navbar-expand-lg navbar-dark bg-dark">
        <div className="container">
          <NavLink to="/inventario" className="navbar-brand fw-bold" onClick={() => setMenuAbierto(false)}>Reloop</NavLink>
          <button className="navbar-toggler" type="button" aria-controls="menu" aria-expanded={menuAbierto}
                  aria-label="Abrir el menú" onClick={() => setMenuAbierto(a => !a)}>
            <span className="navbar-toggler-icon" />
          </button>
          <div id="menu" className={`collapse navbar-collapse ${menuAbierto ? 'show' : ''}`}>
            <ul className="navbar-nav me-auto">
              {ENLACES.filter(e => !e.soloAdmin || usuario.rol === 'ADMIN').map(e => (
                <li key={e.a} className="nav-item">
                  <NavLink to={e.a} end={e.exacto} className="nav-link" onClick={() => setMenuAbierto(false)}>
                    {e.texto}
                  </NavLink>
                </li>
              ))}
            </ul>
            <div className="d-flex align-items-center gap-3 py-2 py-lg-0">
              <span className="navbar-text">
                {usuario.nombre}
                {usuario.rol === 'ADMIN' && <span className="badge text-bg-warning ms-2">Admin</span>}
              </span>
              <button className="btn btn-outline-light btn-sm" onClick={salir}>Salir</button>
            </div>
          </div>
        </div>
      </nav>
      <main className="container py-4">
        <Outlet />
      </main>
    </>
  )
}
