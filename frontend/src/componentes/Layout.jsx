import { useEffect, useState } from 'react'
import { NavLink, Outlet, useNavigate } from 'react-router'
import { useAuth } from '../auth'

// Enlaces del menú lateral, por grupos. «exacto»: solo se marca en esa ruta
// (/ventas no se marca en /ventas/nueva). «soloAdmin»: no lo ve el empleado.
const GRUPOS = [
  {
    titulo: 'Operaciones',
    enlaces: [
      { a: '/compras/nueva', texto: 'Nueva compra', icono: 'bi-bag-plus' },
      { a: '/ventas/nueva', texto: 'Nueva venta', icono: 'bi-cart-plus' },
    ],
  },
  {
    titulo: 'Consultas',
    enlaces: [
      { a: '/inventario', texto: 'Inventario', icono: 'bi-box-seam' },
      { a: '/ventas', texto: 'Ventas', icono: 'bi-receipt', exacto: true },
      { a: '/compras', texto: 'Compras', icono: 'bi-bag', exacto: true },
      { a: '/vendedores', texto: 'Vendedores', icono: 'bi-people' },
      { a: '/libro', texto: 'Libro registro', icono: 'bi-journal-text' },
    ],
  },
  {
    titulo: 'Administración',
    soloAdmin: true,
    enlaces: [
      { a: '/estadisticas', texto: 'Estadísticas', icono: 'bi-bar-chart' },
      { a: '/usuarios', texto: 'Usuarios', icono: 'bi-person-gear' },
    ],
  },
]

const CLAVE_PLEGADA = 'reloop.menuPlegado'

// localStorage puede no estar disponible (modo privado, bloqueado…): entonces no se recuerda y ya está
function leerPlegada() {
  try {
    return localStorage.getItem(CLAVE_PLEGADA) === 'si'
  } catch {
    return false
  }
}

function guardarPlegada(plegada) {
  try {
    localStorage.setItem(CLAVE_PLEGADA, plegada ? 'si' : 'no')
  } catch {
    // sin almacenamiento: la preferencia dura hasta recargar
  }
}

export default function Layout() {
  const { usuario, logout } = useAuth()
  const navigate = useNavigate()
  const [plegada, setPlegada] = useState(leerPlegada) // escritorio: solo iconos
  const [abierta, setAbierta] = useState(false)       // móvil: panel deslizante abierto

  // En el móvil, Escape cierra el panel
  useEffect(() => {
    if (!abierta) return
    const tecla = e => { if (e.key === 'Escape') setAbierta(false) }
    document.addEventListener('keydown', tecla)
    return () => document.removeEventListener('keydown', tecla)
  }, [abierta])

  function alternarPlegada() {
    setPlegada(p => {
      guardarPlegada(!p)
      return !p
    })
  }

  function salir() {
    logout()
    navigate('/login', { replace: true })
  }

  const esAdmin = usuario.rol === 'ADMIN'
  const cerrar = () => setAbierta(false)

  return (
    <div className={`con-lateral ${plegada ? 'plegada' : ''}`}>
      {/* ---------- Barra superior (solo móvil y tablet) ---------- */}
      <header className="barra-movil navbar navbar-dark bg-dark px-3">
        <button className="btn btn-link text-white p-0 fs-3 lh-1" type="button" aria-label="Abrir el menú"
                aria-controls="menu-lateral" aria-expanded={abierta} onClick={() => setAbierta(true)}>
          <i className="bi bi-list" />
        </button>
        <NavLink to="/inventario" className="navbar-brand fw-bold mb-0">Reloop</NavLink>
        <span style={{ width: 28 }} />
      </header>

      {abierta && <div className="lateral-fondo" onClick={cerrar} aria-hidden="true" />}

      {/* ---------- Menú lateral ---------- */}
      <nav id="menu-lateral" className={`lateral bg-dark text-white ${abierta ? 'abierta' : ''}`} aria-label="Menú principal">
        <div className="lateral-cabecera">
          <NavLink to="/inventario" className="lateral-marca" onClick={cerrar} title="Reloop">
            <i className="bi bi-recycle" />
            <span className="lateral-texto">Reloop</span>
          </NavLink>
          {/* Plegar o desplegar (escritorio) */}
          <button className="btn btn-sm btn-outline-light lateral-plegar" type="button" onClick={alternarPlegada}
                  aria-label={plegada ? 'Desplegar el menú' : 'Plegar el menú'} title={plegada ? 'Desplegar' : 'Plegar'}>
            <i className={`bi ${plegada ? 'bi-chevron-right' : 'bi-chevron-left'}`} />
          </button>
          {/* Cerrar (móvil) */}
          <button className="btn btn-link text-white lateral-cerrar p-0 fs-4" type="button" aria-label="Cerrar el menú"
                  onClick={cerrar}>
            <i className="bi bi-x-lg" />
          </button>
        </div>

        <div className="lateral-enlaces">
          {GRUPOS.filter(g => !g.soloAdmin || esAdmin).map(g => (
            <div key={g.titulo} className="mb-3">
              <div className="lateral-grupo">{g.titulo}</div>
              <ul className="nav flex-column">
                {g.enlaces.map(e => (
                  <li key={e.a} className="nav-item">
                    <NavLink to={e.a} end={e.exacto} className="nav-link lateral-enlace" onClick={cerrar}
                             title={e.texto} aria-label={e.texto}>
                      <i className={`bi ${e.icono}`} />
                      <span className="lateral-texto">{e.texto}</span>
                    </NavLink>
                  </li>
                ))}
              </ul>
            </div>
          ))}
        </div>

        <div className="lateral-pie">
          <div className="lateral-usuario" title={usuario.nombre}>
            <i className="bi bi-person-circle" />
            <span className="lateral-texto">
              {usuario.nombre}
              {esAdmin && <span className="badge text-bg-warning ms-2">Admin</span>}
            </span>
          </div>
          <button className="btn btn-outline-light btn-sm w-100 mt-2 lateral-salir" onClick={salir} title="Salir"
                  aria-label="Salir">
            <i className="bi bi-box-arrow-left" />
            <span className="lateral-texto ms-2">Salir</span>
          </button>
        </div>
      </nav>

      <main className="contenido">
        <div className="container-fluid py-4 px-3 px-lg-4" style={{ maxWidth: 1320 }}>
          <Outlet />
        </div>
      </main>
    </div>
  )
}
