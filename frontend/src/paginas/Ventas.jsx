import { useEffect, useState } from 'react'
import { Link, useNavigate } from 'react-router'
import { api } from '../api'
import Paginacion from '../componentes/Paginacion'
import { ESTADOS_VENTA, METODOS_PAGO } from '../estados'
import { euros, fechaHora } from '../formato'

export default function Ventas() {
  const navigate = useNavigate()
  const [pagina, setPagina] = useState(0)
  const [resultado, setResultado] = useState(null) // { pagina, datos, error }

  useEffect(() => {
    let vigente = true
    api(`/ventas?pagina=${pagina}`)
      .then(datos => { if (vigente) setResultado({ pagina, datos, error: null }) })
      .catch(e => { if (vigente) setResultado(r => ({ pagina, datos: r?.datos ?? null, error: e.message })) })
    return () => { vigente = false }
  }, [pagina])

  const datos = resultado?.datos
  const cargando = resultado?.pagina !== pagina

  return (
    <>
      <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
        <h1 className="h3 mb-0">Ventas</h1>
        <Link to="/ventas/nueva" className="btn btn-primary">+ Nueva venta</Link>
      </div>

      {resultado?.error && <div className="alert alert-danger">{resultado.error}</div>}
      {!datos && cargando && (
        <div className="text-center py-5"><div className="spinner-border text-secondary" role="status" /></div>
      )}

      {datos && datos.contenido.length === 0 && (
        <div className="alert alert-light border">Todavía no hay ventas.</div>
      )}

      {datos && datos.contenido.length > 0 && (
        <>
          <div className={`table-responsive bg-white border rounded mb-3 ${cargando ? 'opacity-50' : ''}`}>
            <table className="table table-hover align-middle mb-0">
              <thead className="table-light">
                <tr>
                  <th>Ticket</th>
                  <th className="d-none d-md-table-cell">Fecha</th>
                  <th>Artículos</th>
                  <th className="d-none d-sm-table-cell">Pago</th>
                  <th className="text-end">Total</th>
                  <th>Estado</th>
                </tr>
              </thead>
              <tbody>
                {datos.contenido.map(v => {
                  const devueltas = v.lineas.filter(l => l.devolucion).length
                  const estado = ESTADOS_VENTA[v.estado]
                  return (
                    <tr key={v.id} role="button" onClick={() => navigate(`/ventas/${v.id}`)}>
                      <td>
                        <Link to={`/ventas/${v.id}`} className="fw-semibold text-decoration-none text-nowrap"
                              onClick={e => e.stopPropagation()}>
                          {v.numeroTicket}
                        </Link>
                        <div className="small text-muted d-md-none">{fechaHora(v.fechaHora)}</div>
                      </td>
                      <td className="d-none d-md-table-cell text-nowrap">{fechaHora(v.fechaHora)}</td>
                      <td>
                        <div className="text-truncate" style={{ maxWidth: 280 }}>
                          {v.lineas.map(l => l.descripcion).join(', ')}
                        </div>
                        {devueltas > 0 && (
                          <span className="badge text-bg-warning">
                            {devueltas === 1 ? '1 devolución' : `${devueltas} devoluciones`}
                          </span>
                        )}
                      </td>
                      <td className="d-none d-sm-table-cell">{METODOS_PAGO[v.metodoPago]}</td>
                      <td className="text-end text-nowrap">{euros(v.total)}</td>
                      <td><span className={`badge ${estado.clase}`}>{estado.texto}</span></td>
                    </tr>
                  )
                })}
              </tbody>
            </table>
          </div>
          <Paginacion pagina={datos.pagina} totalPaginas={datos.totalPaginas} onCambiar={setPagina} />
        </>
      )}
    </>
  )
}
