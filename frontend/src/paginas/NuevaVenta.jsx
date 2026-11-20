import { Fragment, useEffect, useState } from 'react'
import { Link } from 'react-router'
import { abrirPdf, api } from '../api'
import { euros } from '../formato'

const METODOS = [
  { valor: 'EFECTIVO', texto: 'Efectivo' },
  { valor: 'TARJETA', texto: 'Tarjeta' },
]

export default function NuevaVenta() {
  const [texto, setTexto] = useState('')
  const [busqueda, setBusqueda] = useState('')
  const [resultado, setResultado] = useState(null) // { clave, articulos, error }
  const [lineas, setLineas] = useState([])         // [{ articulo, precio }] — precio como texto del input
  const [metodoPago, setMetodoPago] = useState('EFECTIVO')
  const [error, setError] = useState(null)
  const [enviando, setEnviando] = useState(false)
  const [vendida, setVendida] = useState(null)     // la venta que devuelve la API

  // Búsqueda 300 ms después de dejar de escribir
  useEffect(() => {
    const espera = setTimeout(() => setBusqueda(texto.trim()), 300)
    return () => clearTimeout(espera)
  }, [texto])

  // Solo artículos EN_TIENDA (regla V2); sin texto, los más recientes
  const params = new URLSearchParams({ estado: 'EN_TIENDA', pagina: 0 })
  if (busqueda) params.set('texto', busqueda)
  const clave = params.toString()

  useEffect(() => {
    let vigente = true
    api(`/articulos?${clave}`)
      .then(p => { if (vigente) setResultado({ clave, articulos: p.contenido, error: null }) })
      .catch(e => { if (vigente) setResultado({ clave, articulos: [], error: e.message }) })
    return () => { vigente = false }
  }, [clave])

  const buscando = resultado?.clave !== clave
  const enLaVenta = id => lineas.some(l => l.articulo.id === id)
  const precioDe = l => (l.precio === '' ? Number(l.articulo.precioVenta) : Number(l.precio))
  const total = lineas.reduce((suma, l) => suma + (precioDe(l) || 0), 0)

  function anadir(articulo) {
    if (enLaVenta(articulo.id)) return // regla V1: cada artículo una sola vez
    setLineas(prev => [...prev, { articulo, precio: String(articulo.precioVenta) }])
  }

  function quitar(id) {
    setLineas(prev => prev.filter(l => l.articulo.id !== id))
  }

  function cambiarPrecio(id, precio) {
    setLineas(prev => prev.map(l => (l.articulo.id === id ? { ...l, precio } : l)))
  }

  async function confirmar() {
    setError(null)
    setEnviando(true)
    // La pestaña del ticket se abre ya, en el clic; si no, el navegador la bloquearía como emergente
    const pestana = window.open('', '_blank')
    try {
      const venta = await api('/ventas', {
        method: 'POST',
        body: {
          metodoPago,
          // V3: el precio por defecto es el PVP; si se cambia, es un descuento
          lineas: lineas.map(l => ({ articuloId: l.articulo.id, precio: precioDe(l) })),
        },
      })
      setVendida(venta)
      await abrirPdf(`/ventas/${venta.id}/ticket`, pestana)
    } catch (e) {
      pestana?.close()
      setError(e.campos ? 'Revisa los precios: no pueden ser negativos.' : e.message)
    } finally {
      setEnviando(false)
    }
  }

  function nuevaVenta() {
    setLineas([])
    setTexto('')
    setMetodoPago('EFECTIVO')
    setVendida(null)
    setError(null)
  }

  if (vendida) {
    return <VentaRealizada venta={vendida} onNueva={nuevaVenta} />
  }

  const preciosValidos = lineas.every(l => l.precio === '' || Number(l.precio) >= 0)

  return (
    <>
      <h1 className="h3 mb-4">Nueva venta</h1>
      {error && <div className="alert alert-danger">{error}</div>}

      <div className="row g-4">
        {/* ---------- Buscador ---------- */}
        <div className="col-lg-6">
          <div className="card h-100">
            <div className="card-header fw-semibold">Artículos en tienda</div>
            <div className="card-body">
              <input type="search" className="form-control mb-3" value={texto} autoFocus
                     onChange={e => setTexto(e.target.value)}
                     placeholder="Buscar por descripción, categoría, marca, modelo o nº de serie (sin importar tildes ni erratas)" />
              {resultado?.error && <div className="alert alert-danger py-2">{resultado.error}</div>}
              {buscando && !resultado && <div className="spinner-border spinner-border-sm text-secondary" role="status" />}
              {resultado && resultado.articulos.length === 0 && !resultado.error && (
                <p className="text-muted mb-0">No hay artículos en tienda con esa búsqueda.</p>
              )}
              <ul className={`list-group ${buscando ? 'opacity-50' : ''}`}>
                {resultado?.articulos.map(a => (
                  <li key={a.id} className="list-group-item d-flex justify-content-between align-items-center gap-2">
                    <div className="text-truncate">
                      <div className="fw-semibold text-truncate">{a.descripcion}</div>
                      <div className="small text-muted">{[a.marca, a.modelo].filter(Boolean).join(' · ') || a.categoria}</div>
                    </div>
                    <div className="d-flex align-items-center gap-2 flex-shrink-0">
                      <span className="text-nowrap">{euros(a.precioVenta)}</span>
                      <button className="btn btn-sm btn-outline-primary" onClick={() => anadir(a)} disabled={enLaVenta(a.id)}>
                        {enLaVenta(a.id) ? 'Añadido' : 'Añadir'}
                      </button>
                    </div>
                  </li>
                ))}
              </ul>
            </div>
          </div>
        </div>

        {/* ---------- La venta ---------- */}
        <div className="col-lg-6">
          <div className="card h-100">
            <div className="card-header fw-semibold">Venta</div>
            <div className="card-body d-flex flex-column">
              {lineas.length === 0 ? (
                <p className="text-muted">Añade artículos desde el buscador.</p>
              ) : (
                <ul className="list-group mb-3">
                  {lineas.map(l => {
                    const rebaja = l.precio !== '' && Number(l.precio) < Number(l.articulo.precioVenta)
                    return (
                      <li key={l.articulo.id} className="list-group-item">
                        <div className="d-flex justify-content-between align-items-start gap-2">
                          <div className="fw-semibold">{l.articulo.descripcion}</div>
                          <button className="btn-close" aria-label={`Quitar ${l.articulo.descripcion}`}
                                  onClick={() => quitar(l.articulo.id)} />
                        </div>
                        <div className="d-flex align-items-center gap-2 mt-2">
                          <label className="small text-muted" htmlFor={`precio-${l.articulo.id}`}>Precio (€)</label>
                          <input id={`precio-${l.articulo.id}`} type="number" min={0} step="0.01" inputMode="decimal"
                                 className={`form-control form-control-sm ${Number(l.precio) < 0 ? 'is-invalid' : ''}`}
                                 style={{ maxWidth: 120 }} value={l.precio}
                                 onChange={e => cambiarPrecio(l.articulo.id, e.target.value)} />
                          <span className="small text-muted text-nowrap">
                            PVP {euros(l.articulo.precioVenta)}
                            {rebaja && <span className="badge text-bg-info ms-1">Descuento</span>}
                          </span>
                        </div>
                      </li>
                    )
                  })}
                </ul>
              )}

              <div className="mt-auto">
                <fieldset className="mb-3">
                  <legend className="form-label fs-6">Método de pago</legend>
                  <div className="btn-group w-100" role="group">
                    {METODOS.map(m => (
                      <Fragment key={m.valor}>
                        <input type="radio" className="btn-check" name="metodoPago" id={m.valor} value={m.valor}
                               checked={metodoPago === m.valor} onChange={() => setMetodoPago(m.valor)} />
                        <label className="btn btn-outline-secondary" htmlFor={m.valor}>{m.texto}</label>
                      </Fragment>
                    ))}
                  </div>
                </fieldset>

                <div className="d-flex justify-content-between align-items-center border-top pt-3">
                  <div className="fs-4">Total <strong>{euros(total)}</strong></div>
                  <button className="btn btn-success btn-lg" onClick={confirmar}
                          disabled={lineas.length === 0 || !preciosValidos || enviando}>
                    {enviando ? 'Vendiendo…' : 'Confirmar venta'}
                  </button>
                </div>
                <p className="small text-muted mt-2 mb-0">IVA incluido. Al confirmar se abre el ticket en una pestaña nueva.</p>
              </div>
            </div>
          </div>
        </div>
      </div>
    </>
  )
}

function VentaRealizada({ venta, onNueva }) {
  const [error, setError] = useState(null)
  return (
    <>
      <div className="alert alert-success">
        <h1 className="h4 alert-heading mb-1">Venta realizada</h1>
        Ticket <strong>{venta.numeroTicket}</strong> · {euros(venta.total)} · {venta.metodoPago === 'TARJETA' ? 'Tarjeta' : 'Efectivo'}
      </div>
      {error && <div className="alert alert-danger">{error}</div>}
      <ul className="list-group mb-3">
        {venta.lineas.map(l => (
          <li key={l.id} className="list-group-item d-flex justify-content-between">
            <span>{l.descripcion}</span><span>{euros(l.precio)}</span>
          </li>
        ))}
      </ul>
      <div className="d-flex flex-wrap gap-2">
        <button className="btn btn-primary"
                onClick={() => abrirPdf(`/ventas/${venta.id}/ticket`).catch(e => setError(e.message))}>
          Ver ticket
        </button>
        <button className="btn btn-outline-secondary" onClick={onNueva}>Nueva venta</button>
        <Link to={`/ventas/${venta.id}`} className="btn btn-link">Ver la venta</Link>
      </div>
    </>
  )
}
