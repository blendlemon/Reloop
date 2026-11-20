import { useEffect, useState } from 'react'
import { Link, useNavigate } from 'react-router'
import { api } from '../api'
import Paginacion from '../componentes/Paginacion'

/** Vendedores particulares: todos los consultan; el administrador edita sus datos desde la ficha */
export default function Vendedores() {
  const navigate = useNavigate()
  const [texto, setTexto] = useState('')
  const [busqueda, setBusqueda] = useState('')
  const [pagina, setPagina] = useState(0)
  const [resultado, setResultado] = useState(null) // { clave, datos, error }

  // Busca 300 ms después de dejar de escribir
  useEffect(() => {
    const espera = setTimeout(() => setBusqueda(texto.trim()), 300)
    return () => clearTimeout(espera)
  }, [texto])

  const params = new URLSearchParams({ pagina })
  if (busqueda) params.set('texto', busqueda)
  const clave = params.toString()

  useEffect(() => {
    let vigente = true
    api(`/vendedores/lista?${clave}`)
      .then(datos => { if (vigente) setResultado({ clave, datos, error: null }) })
      .catch(e => { if (vigente) setResultado(r => ({ clave, datos: r?.datos ?? null, error: e.message })) })
    return () => { vigente = false }
  }, [clave])

  const datos = resultado?.datos
  const cargando = resultado?.clave !== clave

  return (
    <>
      <h1 className="h3 mb-3">Vendedores</h1>
      <input type="search" className="form-control mb-3" value={texto}
             onChange={e => { setTexto(e.target.value); setPagina(0) }}
             placeholder="Buscar por nombre, apellidos o documento (sin importar tildes)" />

      {resultado?.error && <div className="alert alert-danger">{resultado.error}</div>}
      {!datos && cargando && (
        <div className="text-center py-5"><div className="spinner-border text-secondary" role="status" /></div>
      )}
      {datos && datos.contenido.length === 0 && (
        <div className="alert alert-light border">No hay vendedores con esa búsqueda.</div>
      )}

      {datos && datos.contenido.length > 0 && (
        <>
          <p className="text-muted small mb-2">{datos.total === 1 ? '1 vendedor' : `${datos.total} vendedores`}</p>
          <div className={`table-responsive bg-white border rounded mb-3 ${cargando ? 'opacity-50' : ''}`}>
            <table className="table table-hover align-middle mb-0">
              <thead className="table-light">
                <tr>
                  <th>Nombre</th>
                  <th>Documento</th>
                  <th className="d-none d-md-table-cell">Domicilio</th>
                  <th className="d-none d-lg-table-cell">Teléfono</th>
                  <th className="text-end">Compras</th>
                </tr>
              </thead>
              <tbody>
                {datos.contenido.map(({ vendedor: v, numCompras }) => (
                  <tr key={v.id} role="button" onClick={() => navigate(`/vendedores/${v.id}`)}>
                    <td>
                      <Link to={`/vendedores/${v.id}`} className="fw-semibold text-decoration-none"
                            onClick={e => e.stopPropagation()}>
                        {v.nombre} {v.apellidos}
                      </Link>
                    </td>
                    <td className="text-nowrap">{v.tipoDocumento} {v.numeroDocumento}</td>
                    <td className="d-none d-md-table-cell">{v.domicilio}</td>
                    <td className="d-none d-lg-table-cell">{v.telefono ?? '—'}</td>
                    <td className="text-end">{numCompras}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <Paginacion pagina={datos.pagina} totalPaginas={datos.totalPaginas} onCambiar={setPagina} />
        </>
      )}
    </>
  )
}
