import { useCallback, useEffect, useState } from 'react'
import { Link, useParams } from 'react-router'
import { api } from '../api'
import { useAuth } from '../auth'
import EstadoArticulo from '../componentes/EstadoArticulo'
import Campo from '../componentes/Campo'
import Modal from '../componentes/Modal'
import { CONSERVACIONES, MOTIVOS_RETIRADA, MOVIMIENTOS } from '../estados'
import { diasDesde, euros, fechaHora } from '../formato'
import { useAccion } from '../useAccion'

export default function Articulo() {
  const { id } = useParams()
  const { usuario } = useAuth()
  const esAdmin = usuario.rol === 'ADMIN'

  const [ficha, setFicha] = useState(null) // { articulo, historial }
  const [error, setError] = useState(null)
  const [accion, setAccion] = useState(null) // 'precio' | 'retirar' | 'reactivar' | 'corregir' | null
  const [aviso, setAviso] = useState(null)   // mensaje tras una acción correcta

  const cargar = useCallback(
    () => api(`/articulos/${id}`).then(f => { setFicha(f); setError(null) }).catch(e => setError(e.message)),
    [id])

  useEffect(() => { cargar() }, [cargar])

  // Tras una acción correcta: se cierra el modal y se recarga la ficha (estado, precio e historial)
  async function hecho(mensaje) {
    setAccion(null)
    setAviso(mensaje)
    await cargar()
  }

  if (error && !ficha) {
    return (
      <>
        <div className="alert alert-danger">{error}</div>
        <Link to="/inventario">← Volver al inventario</Link>
      </>
    )
  }
  if (!ficha) {
    return <div className="text-center py-5"><div className="spinner-border text-secondary" role="status" /></div>
  }

  const a = ficha.articulo
  // Acciones según estado y rol. La seguridad real está en el backend: esto solo evita botones inútiles
  const puedeCambiarPrecio = a.estado === 'EN_TIENDA'
  const puedeRetirar = esAdmin && a.estado === 'EN_TIENDA'
  const puedeReactivar = esAdmin && a.estado === 'RETIRADO'
  const puedeCorregir = esAdmin && a.estado !== 'ANULADO' // regla I2
  const v = ficha.vendedor

  return (
    <>
      <Link to="/inventario" className="text-decoration-none small">← Inventario</Link>

      <div className="d-flex flex-wrap justify-content-between align-items-start gap-2 mt-2 mb-3">
        <div>
          <h1 className="h3 mb-1">{a.descripcion}</h1>
          <EstadoArticulo estado={a.estado} />
          {a.estado === 'EN_TIENDA' && <span className="text-muted small ms-2">{diasDesde(a.fechaAlta)} días en tienda</span>}
        </div>
        <div className="d-flex flex-wrap gap-2">
          {puedeCambiarPrecio && (
            <button className="btn btn-primary" onClick={() => setAccion('precio')}>Cambiar precio</button>
          )}
          {puedeRetirar && (
            <button className="btn btn-outline-warning" onClick={() => setAccion('retirar')}>Retirar</button>
          )}
          {puedeReactivar && (
            <button className="btn btn-outline-success" onClick={() => setAccion('reactivar')}>Reactivar</button>
          )}
          {puedeCorregir && (
            <button className="btn btn-outline-secondary" onClick={() => setAccion('corregir')}>Corregir datos</button>
          )}
        </div>
      </div>

      {aviso && (
        <div className="alert alert-success alert-dismissible">
          {aviso}
          <button type="button" className="btn-close" aria-label="Cerrar" onClick={() => setAviso(null)} />
        </div>
      )}

      <div className="row g-4">
        {/* ---------- Datos ---------- */}
        <div className="col-lg-5">
          <div className="card">
            <div className="card-body">
              <div className="d-flex justify-content-between mb-3">
                <div>
                  <div className="text-muted small">Precio de venta</div>
                  <div className="fs-3 fw-semibold">{euros(a.precioVenta)}</div>
                </div>
                <div className="text-end">
                  <div className="text-muted small">Precio de compra</div>
                  <div className="fs-5">{euros(a.precioCompra)}</div>
                </div>
              </div>
              <dl className="row mb-0 small">
                <Dato titulo="Nº del libro registro" valor={a.numeroLibro} />
                <Dato titulo="Compra" valor={`nº ${a.compraId}`} />
                <Dato titulo="Categoría" valor={a.categoria} />
                <Dato titulo="Marca" valor={a.marca} />
                <Dato titulo="Modelo" valor={a.modelo} />
                <Dato titulo="Número de serie" valor={a.numeroSerie} />
                <Dato titulo="Rasgos" valor={a.rasgos} />
                <Dato titulo="Conservación" valor={CONSERVACIONES[a.conservacion]} />
                <Dato titulo="Fecha de alta" valor={fechaHora(a.fechaAlta)} />
              </dl>
            </div>
          </div>

          {/* Vendedor (sus datos actuales). Se editan desde su ficha */}
          <div className="card mt-3">
            <div className="card-header d-flex justify-content-between align-items-center">
              <span className="fw-semibold">Vendedor</span>
              <Link to={`/vendedores/${v.id}`} className="btn btn-link btn-sm p-0">Ver ficha</Link>
            </div>
            <div className="card-body">
              <dl className="row mb-0 small">
                <Dato titulo="Nombre" valor={`${v.nombre} ${v.apellidos}`} />
                <Dato titulo="Documento" valor={`${v.tipoDocumento} ${v.numeroDocumento}`} />
                <Dato titulo="Domicilio" valor={v.domicilio} />
                <Dato titulo="Teléfono" valor={v.telefono} />
              </dl>
            </div>
          </div>
        </div>

        {/* ---------- Historial ---------- */}
        <div className="col-lg-7">
          <h2 className="h5 mb-3">Historial</h2>
          <ol className="list-unstyled border-start border-2 ms-2 ps-3 mb-0">
            {ficha.historial.map(m => {
              const tipo = MOVIMIENTOS[m.tipo] ?? { texto: m.tipo, color: 'secondary' }
              return (
                <li key={m.id} className="position-relative mb-3">
                  <span className={`position-absolute top-0 translate-middle rounded-circle bg-${tipo.color}`}
                        style={{ left: '-1rem', width: 12, height: 12, marginTop: 7 }} />
                  <div className="fw-semibold">{tipo.texto}</div>
                  {m.detalle && <div>{m.detalle}</div>}
                  <div className="small text-muted">{fechaHora(m.fechaHora)} · {m.usuario}</div>
                </li>
              )
            })}
          </ol>
        </div>
      </div>

      {accion === 'precio' && (
        <CambiarPrecio articulo={a} onCerrar={() => setAccion(null)} onHecho={hecho} />
      )}
      {accion === 'retirar' && (
        <Retirar articulo={a} onCerrar={() => setAccion(null)} onHecho={hecho} />
      )}
      {accion === 'reactivar' && (
        <Reactivar articulo={a} onCerrar={() => setAccion(null)} onHecho={hecho} />
      )}
      {accion === 'corregir' && (
        <CorregirArticulo articulo={a} onCerrar={() => setAccion(null)} onHecho={hecho} />
      )}
    </>
  )
}

/** Regla I2 (administrador): corrige los datos descriptivos; queda en el historial y en el libro */
function CorregirArticulo({ articulo, onCerrar, onHecho }) {
  const [datos, setDatos] = useState({
    descripcion: articulo.descripcion, categoria: articulo.categoria, marca: articulo.marca ?? '',
    modelo: articulo.modelo ?? '', numeroSerie: articulo.numeroSerie ?? '', rasgos: articulo.rasgos ?? '',
    conservacion: articulo.conservacion, motivo: '',
  })
  const [errores, setErrores] = useState({})
  const { enviando, error, enviar } = useAccion()
  const cambiar = campo => valor => setDatos(d => ({ ...d, [campo]: valor }))

  return (
    <Modal titulo="Corregir datos del artículo" textoConfirmar="Guardar corrección"
           onCerrar={onCerrar} enviando={enviando} error={error}
           onConfirmar={() => enviar(
             () => api(`/articulos/${articulo.id}/correccion`, { method: 'PATCH', body: datos })
               .catch(e => { setErrores(e.campos ?? {}); throw e }),
             () => onHecho('Datos corregidos. La corrección consta en el historial y en el libro registro.'))}>
      <p className="small text-muted">
        Solo para errores al registrar. El cambio y el motivo quedan anotados en el libro registro.
      </p>
      <Campo id="c-descripcion" etiqueta="Descripción" valor={datos.descripcion} onChange={cambiar('descripcion')} error={errores.descripcion} />
      <div className="row g-2">
        <div className="col-6"><Campo id="c-categoria" etiqueta="Categoría" valor={datos.categoria} onChange={cambiar('categoria')} error={errores.categoria} /></div>
        <div className="col-6">
          <label htmlFor="c-conservacion" className="form-label small mb-1">Conservación</label>
          <select id="c-conservacion" className="form-select form-select-sm mb-2" value={datos.conservacion}
                  onChange={e => cambiar('conservacion')(e.target.value)}>
            {Object.entries(CONSERVACIONES).map(([valor, texto]) => <option key={valor} value={valor}>{texto}</option>)}
          </select>
        </div>
        <div className="col-6"><Campo id="c-marca" etiqueta="Marca" valor={datos.marca} onChange={cambiar('marca')} error={errores.marca} /></div>
        <div className="col-6"><Campo id="c-modelo" etiqueta="Modelo" valor={datos.modelo} onChange={cambiar('modelo')} error={errores.modelo} /></div>
      </div>
      <Campo id="c-serie" etiqueta="Número de serie" valor={datos.numeroSerie} onChange={cambiar('numeroSerie')} error={errores.numeroSerie} />
      <Campo id="c-rasgos" etiqueta="Rasgos" valor={datos.rasgos} onChange={cambiar('rasgos')} error={errores.rasgos} />
      <Campo id="c-motivo" etiqueta="Motivo de la corrección *" valor={datos.motivo} onChange={cambiar('motivo')}
             error={errores.motivo} placeholder="Por ejemplo: errata al registrar la marca" required />
    </Modal>
  )
}

function Dato({ titulo, valor }) {
  return (
    <>
      <dt className="col-5 fw-normal text-muted">{titulo}</dt>
      <dd className="col-7">{valor ?? '—'}</dd>
    </>
  )
}

/** Regla I1: solo en tienda; el historial guarda el precio anterior y el nuevo */
function CambiarPrecio({ articulo, onCerrar, onHecho }) {
  const [precio, setPrecio] = useState(String(articulo.precioVenta))
  const { enviando, error, enviar } = useAccion()
  return (
    <Modal titulo="Cambiar precio de venta" onCerrar={onCerrar} enviando={enviando} error={error}
           onConfirmar={() => enviar(
             () => api(`/articulos/${articulo.id}/precio`, {
               method: 'PATCH', body: { precioVenta: precio === '' ? null : Number(precio) },
             }),
             () => onHecho(`Precio cambiado a ${euros(precio)}.`))}>
      <p className="text-muted small">Precio actual: {euros(articulo.precioVenta)}</p>
      <label htmlFor="precio" className="form-label">Nuevo precio (€)</label>
      <input id="precio" type="number" min={0} step="0.01" inputMode="decimal" className="form-control"
             value={precio} onChange={e => setPrecio(e.target.value)} required autoFocus />
    </Modal>
  )
}

/** Regla I3 (administrador): de en tienda a retirado, con un motivo de la lista */
function Retirar({ articulo, onCerrar, onHecho }) {
  const [motivo, setMotivo] = useState('DETERIORO')
  const [detalle, setDetalle] = useState('')
  const { enviando, error, enviar } = useAccion()
  return (
    <Modal titulo="Retirar artículo" textoConfirmar="Retirar" claseConfirmar="btn-warning"
           onCerrar={onCerrar} enviando={enviando} error={error}
           onConfirmar={() => enviar(
             () => api(`/articulos/${articulo.id}/retirada`, {
               method: 'POST', body: { motivo, detalle: detalle.trim() || null },
             }),
             () => onHecho('Artículo retirado.'))}>
      <p className="small text-muted">El artículo deja de estar a la venta. Se puede reactivar después.</p>
      <label htmlFor="motivo" className="form-label">Motivo</label>
      <select id="motivo" className="form-select mb-3" value={motivo} onChange={e => setMotivo(e.target.value)}>
        {Object.entries(MOTIVOS_RETIRADA).map(([valor, texto]) => <option key={valor} value={valor}>{texto}</option>)}
      </select>
      <label htmlFor="detalle" className="form-label">Detalle (opcional)</label>
      <textarea id="detalle" className="form-control" rows={2} maxLength={400}
                value={detalle} onChange={e => setDetalle(e.target.value)} />
    </Modal>
  )
}

/** Regla I3 (administrador): de retirado a en tienda, con motivo */
function Reactivar({ articulo, onCerrar, onHecho }) {
  const [detalle, setDetalle] = useState('')
  const { enviando, error, enviar } = useAccion()
  return (
    <Modal titulo="Reactivar artículo" textoConfirmar="Reactivar" claseConfirmar="btn-success"
           onCerrar={onCerrar} enviando={enviando} error={error}
           onConfirmar={() => enviar(
             () => api(`/articulos/${articulo.id}/reactivacion`, { method: 'POST', body: { detalle: detalle.trim() } }),
             () => onHecho('Artículo de nuevo en tienda.'))}>
      <label htmlFor="detalle" className="form-label">Motivo de la reactivación</label>
      <textarea id="detalle" className="form-control" rows={2} maxLength={400} required autoFocus
                value={detalle} onChange={e => setDetalle(e.target.value)} placeholder="Por ejemplo: reparado" />
    </Modal>
  )
}
