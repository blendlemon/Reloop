import { NavLink, Outlet, useNavigate } from 'react-router'
import { useAuth } from '../auth'

// Enlaces de la barra. Se irán añadiendo los demás a medida que existan sus pantallas:
// Nueva compra, Nueva venta, Ventas, Libro registro, Compras
const ENLACES = [
  { a: '/inventario', texto: 'Inventario' },
]

export default function Layout() {
  const { usuario, logout } = useAuth()
  const navigate = useNavigate()

  function salir() {
    logout()
    navigate('/login', { replace: true })
  }

  return (
    <>
      <nav className="navbar navbar-expand-md navbar-dark bg-dark">
        <div className="container">
          <NavLink to="/inventario" className="navbar-brand fw-bold">Reloop</NavLink>
          <ul className="navbar-nav me-auto">
            {ENLACES.map(e => (
              <li key={e.a} className="nav-item">
                <NavLink to={e.a} className="nav-link">{e.texto}</NavLink>
              </li>
            ))}
          </ul>
          <span className="navbar-text me-3">
            {usuario.nombre}
            {usuario.rol === 'ADMIN' && <span className="badge text-bg-warning ms-2">Admin</span>}
          </span>
          <button className="btn btn-outline-light btn-sm" onClick={salir}>Salir</button>
        </div>
      </nav>
      <main className="container py-4">
        <Outlet />
      </main>
    </>
  )
}
