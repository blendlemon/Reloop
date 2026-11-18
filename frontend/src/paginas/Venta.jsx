import { useCallback, useEffect, useState } from 'react'
import { Link, useParams } from 'react-router'
import { abrirPdf, api } from '../api'
import { useAuth } from '../auth'
import Modal from '../componentes/Modal'
import { DESTINOS_DEVOLUCION, ESTADOS_VENTA, METODOS_PAGO } from '../estados'
import { euros, fechaHora } from '../formato'
import { useAccion } from '../useAccion'

const esDeHoy = iso => new Date(iso).toDateString() === new Date().toDateString()

export default function Venta() {
  const { id } = useParams()
  const { usuario } = useAuth()
  const [venta, setVenta] = useState(null)
  const [error, setError] = useState(null)
  const [aviso, setAviso] = useState(null)
  const [devolviendo, setDevolviendo] = useState(null) // la línea que se devuelve
  const [anulando, setAnulando] = useState(false)

  const cargar = useCallback(
    () => api(`/ventas/${id}`).then(v => { setVenta(v); setError(null) }).catch(e => setError(e.message)),
    [id])

  useEffect(() => { cargar() }, [cargar])

  // Tras devolver o anular: cierra el modal, avisa y muestra la venta tal como queda
  function hecho(ventaActualizada, mensaje) {
    setDevolviendo(null)
    setAnulando(false)
    setVenta(ventaActualizada)
    setAviso(mensaje)
  }

  function verTicket() {
    abrirPdf(`/ventas/${id}/ticket`).catch(e => setError(e.message))
  }

  if (!venta) {
    return error
      ? <><div className="alert alert-danger">{error}</div><Link to="/ventas">← Volver a ventas</Link></>
      : <div className="text-center py-5"><div className="spinner-border text-secondary" role="status" /></div>
  }

  const completada = venta.estado === 'COMPLETADA'
  const conDevoluciones = venta.lineas.some(l => l.devolucion)
  // Regla D2: solo el administrador, el mismo día y sin devoluciones (la API lo vuelve a comprobar)
  const puedeAnular = usuario.rol === 'ADMIN' && completada && esDeHoy(venta.fechaHora) && !conDevoluciones
  const estado = ESTADOS_VENTA[venta.estado]

  return (
    <>
      <Link to="/ventas" className="text-decoration-none small">← Ventas</Link>

      <div className="d-flex flex-wrap justify-content-between align-items-start gap-2 mt-2 mb-3">
        <div>
          <h1 className="h3 mb-1">Ticket {venta.numeroTicket}</h1>
          <span className={`badge ${estado.clase}`}>{estado.texto}</span>
          <span className="text-muted small ms-2">
            {fechaHora(venta.fechaHora)} · {METODOS_PAGO[venta.metodoPago]} · {venta.usuario}
          </span>
        </div>
        <div className="d-flex flex-wrap gap-2">
          <button className="btn btn-outline-primary" onClick={verTicket}>Ver ticket</button>
          {puedeAnular && (
            <button className="btn btn-outline-danger" onClick={() => setAnulando(true)}>Anular venta</button>
          )}
        </div>
      </div>

      {error && <div className="alert alert-danger">{error}</div>}
      {aviso && (
        <div className="alert alert-success alert-dismissible">
          {aviso}
          <button type="button" className="btn-close" aria-label="Cerrar" onClick={() => setAviso(null)} />
        </div>
      )}
      {!completada && (
        <div className="alert alert-secondary">
          <strong>Venta anulada.</strong> Motivo: {venta.motivoAnulacion}. Sus artículos volvieron a la tienda;
          el número de ticket no se reutiliza.
        </div>
      )}

      <div className="table-responsive bg-white border rounded mb-3">
        <table className="table align-middle mb-0">
          <thead className="table-light">
            <tr>
              <th>Artículo</th>
              <th className="text-end">Precio</th>
              <th>Devolución</th>
            </tr>
          </thead>
          <tbody>
            {venta.lineas.map(l => (
              <tr key={l.id}>
                <td><Link to={`/articulos/${l.articuloId}`} className="text-decoration-none">{l.descripcion}</Link></td>
                <td className="text-end text-nowrap">{euros(l.precio)}</td>
                <td>
                  {l.devolucion ? (
                    <div className="small">
                      <span className="badge text-bg-warning me-1">Devuelto</span>
                      {euros(l.devolucion.importe)} · {l.devolucion.destino === 'EN_TIENDA' ? 'a la tienda' : 'retirado'}
                      <div className="text-muted">
                        {fechaHora(l.devolucion.fechaHora)} · {l.devolucion.usuario} · {l.devolucion.motivo}
                      </div>
                    </div>
                  ) : completada ? (
                    <button className="btn btn-sm btn-outline-warning" onClick={() => setDevolviendo(l)}>Devolver</button>
                  ) : (
                    <span className="text-muted small">—</span>
                  )}
                </td>
              </tr>
            ))}
          </tbody>
          <tfoot>
            <tr>
              <th className="text-end">Total (IVA incluido)</th>
              <th className="text-end text-nowrap">{euros(venta.total)}</th>
              <th />
            </tr>
          </tfoot>
        </table>
      </div>

      {usuario.rol === 'ADMIN' && completada && !puedeAnular && (
        <p className="small text-muted">
          Esta venta ya no se puede anular ({conDevoluciones ? 'tiene devoluciones' : 'no es de hoy'}).
          Para deshacerla, registra una devolución.
        </p>
      )}

      {devolviendo && (
        <Devolver venta={venta} linea={devolviendo} onCerrar={() => setDevolviendo(null)} onHecho={hecho} />
      )}
      {anulando && <Anular venta={venta} onCerrar={() => setAnulando(false)} onHecho={hecho} />}
    </>
  )
}

/** Regla D1: por línea, dentro de plazo y una sola vez; el importe es el precio de la línea */
function Devolver({ venta, linea, onCerrar, onHecho }) {
  const [motivo, setMotivo] = useState('')
  const [destino, setDestino] = useState('EN_TIENDA')
  const { enviando, error, enviar } = useAccion()
  return (
    <Modal titulo={`Devolver: ${linea.descripcion}`} textoConfirmar="Registrar devolución" claseConfirmar="btn-warning"
           onCerrar={onCerrar} enviando={enviando} error={error}
           onConfirmar={() => enviar(
             async () => {
               const v = await api(`/ventas/${venta.id}/devoluciones`, {
                 method: 'POST', body: { lineaId: linea.id, motivo: motivo.trim(), destino },
               })
               onHecho(v, `Devolución registrada: se devuelven ${euros(linea.precio)} al cliente.`)
             },
             () => {})}>
      <p className="mb-3">Importe a devolver: <strong>{euros(linea.precio)}</strong></p>
      <label htmlFor="motivo" className="form-label">Motivo</label>
      <input id="motivo" className="form-control mb-3" value={motivo} onChange={e => setMotivo(e.target.value)}
             maxLength={255} required autoFocus placeholder="Por ejemplo: no funciona el mando" />
      <fieldset>
        <legend className="form-label fs-6">¿Qué se hace con el artículo?</legend>
        {Object.entries(DESTINOS_DEVOLUCION).map(([valor, texto]) => (
          <div key={valor} className="form-check">
            <input className="form-check-input" type="radio" name="destino" id={`destino-${valor}`}
                   checked={destino === valor} onChange={() => setDestino(valor)} />
            <label className="form-check-label" htmlFor={`destino-${valor}`}>{texto}</label>
          </div>
        ))}
      </fieldset>
    </Modal>
  )
}

/** Regla D2 (administrador): mismo día y sin devoluciones; los artículos vuelven a la tienda */
function Anular({ venta, onCerrar, onHecho }) {
  const [motivo, setMotivo] = useState('')
  const { enviando, error, enviar } = useAccion()
  return (
    <Modal titulo={`Anular la venta ${venta.numeroTicket}`} textoConfirmar="Anular venta" claseConfirmar="btn-danger"
           onCerrar={onCerrar} enviando={enviando} error={error}
           onConfirmar={() => enviar(
             async () => {
               const v = await api(`/ventas/${venta.id}/anulacion`, { method: 'POST', body: { motivo: motivo.trim() } })
               onHecho(v, 'Venta anulada. Sus artículos vuelven a estar en tienda.')
             },
             () => {})}>
      <p className="small text-muted">
        Solo para errores del propio registro (artículo o precio equivocado). Si el cliente devuelve algo,
        usa «Devolver» en su línea.
      </p>
      <label htmlFor="motivo-anulacion" className="form-label">Motivo</label>
      <input id="motivo-anulacion" className="form-control" value={motivo} onChange={e => setMotivo(e.target.value)}
             maxLength={255} required autoFocus placeholder="Por ejemplo: se cobró el artículo equivocado" />
    </Modal>
  )
}
