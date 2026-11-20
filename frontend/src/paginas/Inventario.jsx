import { useEffect, useState } from 'react'
import { Link, useNavigate } from 'react-router'
import { api } from '../api'
import EstadoArticulo from '../componentes/EstadoArticulo'
import { ESTADOS } from '../estados'
import Paginacion from '../componentes/Paginacion'
import { diasDesde, euros } from '../formato'

export default function Inventario() {
  const navigate = useNavigate()
  const [estado, setEstado] = useState('EN_TIENDA')
  const [texto, setTexto] = useState('')          // lo que se escribe
  const [busqueda, setBusqueda] = useState('')    // lo que se busca (300 ms después de dejar de escribir)
  const [pagina, setPagina] = useState(0)
  // Última respuesta, con la consulta (clave) que la pidió
  const [resultado, setResultado] = useState(null)

  // Espera a que se deje de escribir para no pedir a la API una búsqueda por cada tecla
  useEffect(() => {
    const espera = setTimeout(() => setBusqueda(texto.trim()), 300)
    return () => clearTimeout(espera)
  }, [texto])

  // La consulta actual; la lista se recarga cuando cambia (filtros o página)
  const params = new URLSearchParams({ pagina })
  if (estado) params.set('estado', estado)
  if (busqueda) params.set('texto', busqueda)
  const clave = params.toString()

  useEffect(() => {
    let vigente = true // descarta respuestas de consultas ya superadas
    api(`/articulos?${clave}`)
      .then(datos => { if (vigente) setResultado({ clave, datos, error: null }) })
      .catch(e => { if (vigente) setResultado(r => ({ clave, datos: r?.datos ?? null, error: e.message })) })
    return () => { vigente = false }
  }, [clave])

  const datos = resultado?.datos
  const cargando = resultado?.clave !== clave
  const error = resultado?.clave === clave ? resultado.error : null

  // Al cambiar un filtro se vuelve a la primera página
  function cambiarEstado(valor) {
    setEstado(valor)
    setPagina(0)
  }

  function cambiarTexto(valor) {
    setTexto(valor)
    setPagina(0)
  }

  return (
    <>
      <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
        <h1 className="h3 mb-0">Inventario</h1>
        <Link to="/compras/nueva" className="btn btn-primary">+ Nueva compra</Link>
      </div>

      {/* ---------- Filtros ---------- */}
      <div className="row g-2 mb-3">
        <div className="col-12 col-md-4 col-lg-3">
          <label htmlFor="estado" className="visually-hidden">Estado</label>
          <select id="estado" className="form-select" value={estado} onChange={e => cambiarEstado(e.target.value)}>
            <option value="">Todos los estados</option>
            {Object.entries(ESTADOS).map(([valor, e]) => <option key={valor} value={valor}>{e.texto}</option>)}
          </select>
        </div>
        <div className="col-12 col-md-8 col-lg-9">
          <label htmlFor="texto" className="visually-hidden">Buscar</label>
          <input id="texto" type="search" className="form-control" value={texto}
                 onChange={e => cambiarTexto(e.target.value)}
                 placeholder="Buscar por descripción, categoría, marca, modelo o nº de serie (sin importar tildes ni erratas)" />
        </div>
      </div>

      {error && <div className="alert alert-danger">{error}</div>}

      {/* ---------- Tabla ---------- */}
      {datos && (
        <>
          <p className="text-muted small mb-2">
            {datos.total === 1 ? '1 artículo' : `${datos.total} artículos`}
            {cargando && <span className="spinner-border spinner-border-sm ms-2" role="status" aria-label="Cargando" />}
          </p>

          {datos.contenido.length === 0 ? (
            <div className="alert alert-light border">No hay artículos con estos filtros.</div>
          ) : (
            <div className="table-responsive bg-white border rounded mb-3">
              <table className="table table-hover align-middle mb-0">
                <thead className="table-light">
                  <tr>
                    <th>Artículo</th>
                    <th className="d-none d-md-table-cell">Categoría</th>
                    <th className="text-end">Precio</th>
                    <th>Estado</th>
                    <th className="text-end d-none d-sm-table-cell">Días en tienda</th>
                  </tr>
                </thead>
                <tbody>
                  {datos.contenido.map(a => (
                    <tr key={a.id} role="button" onClick={() => navigate(`/articulos/${a.id}`)}>
                      <td>
                        <Link to={`/articulos/${a.id}`} className="fw-semibold text-decoration-none"
                              onClick={e => e.stopPropagation()}>
                          {a.descripcion}
                        </Link>
                        <div className="small text-muted">
                          {[a.marca, a.modelo].filter(Boolean).join(' · ')}
                          {/* En el móvil la categoría va aquí, porque su columna se oculta */}
                          <span className="d-md-none">{a.marca || a.modelo ? ' · ' : ''}{a.categoria}</span>
                        </div>
                      </td>
                      <td className="d-none d-md-table-cell">{a.categoria}</td>
                      <td className="text-end text-nowrap">{euros(a.precioVenta)}</td>
                      <td><EstadoArticulo estado={a.estado} /></td>
                      <td className="text-end d-none d-sm-table-cell">
                        {a.estado === 'EN_TIENDA' ? diasDesde(a.fechaAlta) : '—'}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}

          <Paginacion pagina={datos.pagina} totalPaginas={datos.totalPaginas} onCambiar={setPagina} />
        </>
      )}

      {!datos && cargando && (
        <div className="text-center py-5"><div className="spinner-border text-secondary" role="status" /></div>
      )}
    </>
  )
}
