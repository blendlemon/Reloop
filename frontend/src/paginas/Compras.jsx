import { useEffect, useState } from 'react'
import { Link } from 'react-router'
import { api } from '../api'
import { useAuth } from '../auth'
import Modal from '../componentes/Modal'
import Paginacion from '../componentes/Paginacion'
import { euros, fechaHora } from '../formato'
import { useAccion } from '../useAccion'

export default function Compras() {
  const { usuario } = useAuth()
  const esAdmin = usuario.rol === 'ADMIN'
  const [pagina, setPagina] = useState(0)
  const [resultado, setResultado] = useState(null) // { pagina, datos, error }
  const [anulando, setAnulando] = useState(null)   // la compra que se va a anular
  const [aviso, setAviso] = useState(null)

  useEffect(() => {
    let vigente = true
    api(`/compras?pagina=${pagina}`)
      .then(datos => { if (vigente) setResultado({ pagina, datos, error: null }) })
      .catch(e => { if (vigente) setResultado(r => ({ pagina, datos: r?.datos ?? null, error: e.message })) })
    return () => { vigente = false }
  }, [pagina])

  const datos = resultado?.datos
  const cargando = resultado?.pagina !== pagina

  // Tras anular, se sustituye la fila por la compra que devuelve la API
  function anulada(compra) {
    setAnulando(null)
    setAviso(`Compra nº ${compra.id} anulada. Sus entradas del libro conservan el número, marcadas como anuladas.`)
    setResultado(r => ({
      ...r,
      datos: { ...r.datos, contenido: r.datos.contenido.map(c => (c.id === compra.id ? compra : c)) },
    }))
  }

  return (
    <>
      <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
        <h1 className="h3 mb-0">Compras</h1>
        <Link to="/compras/nueva" className="btn btn-primary">+ Nueva compra</Link>
      </div>

      {resultado?.error && <div className="alert alert-danger">{resultado.error}</div>}
      {aviso && (
        <div className="alert alert-success alert-dismissible">
          {aviso}
          <button type="button" className="btn-close" aria-label="Cerrar" onClick={() => setAviso(null)} />
        </div>
      )}
      {!datos && cargando && (
        <div className="text-center py-5"><div className="spinner-border text-secondary" role="status" /></div>
      )}

      {datos && (
        <>
          <div className={`table-responsive bg-white border rounded mb-3 ${cargando ? 'opacity-50' : ''}`}>
            <table className="table align-middle mb-0">
              <thead className="table-light">
                <tr>
                  <th>Nº</th>
                  <th className="d-none d-md-table-cell">Fecha</th>
                  <th>Vendedor</th>
                  <th>Artículos</th>
                  <th className="text-end">Pagado</th>
                  <th>Estado</th>
                  {esAdmin && <th />}
                </tr>
              </thead>
              <tbody>
                {datos.contenido.map(c => {
                  const anuladaYa = c.estado === 'ANULADA'
                  // Regla C5: solo si todos sus artículos siguen en tienda (la API lo vuelve a comprobar)
                  const todosEnTienda = c.articulos.every(a => a.estado === 'EN_TIENDA')
                  return (
                    <tr key={c.id} className={anuladaYa ? 'text-muted' : ''}>
                      <td className="fw-semibold">
                        {c.id}
                        <div className="small text-muted fw-normal d-md-none text-nowrap">{fechaHora(c.fechaHora)}</div>
                      </td>
                      <td className="d-none d-md-table-cell text-nowrap">{fechaHora(c.fechaHora)}</td>
                      <td>
                        <Link to={`/vendedores/${c.vendedor.id}`} className="text-reset">{c.vendedor.nombre} {c.vendedor.apellidos}</Link>
                        <div className="small text-muted text-nowrap">{c.vendedor.tipoDocumento} {c.vendedor.numeroDocumento}</div>
                      </td>
                      <td>
                        {c.articulos.map(a => (
                          <div key={a.id} className="small">
                            <span className="text-muted">nº {a.numeroLibro}</span>{' '}
                            <Link to={`/articulos/${a.id}`} className="text-reset">{a.descripcion}</Link>
                          </div>
                        ))}
                      </td>
                      <td className="text-end text-nowrap">{euros(c.total)}</td>
                      <td>
                        {anuladaYa
                          ? <><span className="badge text-bg-secondary">Anulada</span><div className="small">{c.motivoAnulacion}</div></>
                          : <span className="badge text-bg-success">Registrada</span>}
                      </td>
                      {esAdmin && (
                        <td className="text-end">
                          {!anuladaYa && (
                            <button className="btn btn-sm btn-outline-danger" onClick={() => setAnulando(c)}
                                    disabled={!todosEnTienda}
                                    title={todosEnTienda ? '' : 'Algún artículo ya no está en tienda'}>
                              Anular
                            </button>
                          )}
                        </td>
                      )}
                    </tr>
                  )
                })}
              </tbody>
            </table>
          </div>
          <Paginacion pagina={datos.pagina} totalPaginas={datos.totalPaginas} onCambiar={setPagina} />
        </>
      )}

      {anulando && <AnularCompra compra={anulando} onCerrar={() => setAnulando(null)} onHecho={anulada} />}
    </>
  )
}

/** Regla C5 (administrador): los artículos pasan a anulados y sus entradas del libro se marcan, sin borrarse */
function AnularCompra({ compra, onCerrar, onHecho }) {
  const [motivo, setMotivo] = useState('')
  const { enviando, error, enviar } = useAccion()
  return (
    <Modal titulo={`Anular la compra nº ${compra.id}`} textoConfirmar="Anular compra" claseConfirmar="btn-danger"
           onCerrar={onCerrar} enviando={enviando} error={error}
           onConfirmar={() => enviar(
             async () => onHecho(await api(`/compras/${compra.id}/anulacion`, {
               method: 'POST', body: { motivo: motivo.trim() },
             })),
             () => {})}>
      <p className="small text-muted">
        Sus {compra.articulos.length} artículos dejarán de estar a la venta. Las entradas del libro
        (nº {compra.articulos.map(a => a.numeroLibro).join(', ')}) no se borran: quedan marcadas como anuladas con el motivo.
      </p>
      <label htmlFor="motivo-compra" className="form-label">Motivo</label>
      <input id="motivo-compra" className="form-control" value={motivo} onChange={e => setMotivo(e.target.value)}
             maxLength={255} required autoFocus placeholder="Por ejemplo: compra registrada dos veces" />
    </Modal>
  )
}
