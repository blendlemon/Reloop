import { useEffect, useState } from 'react'
import { Navigate } from 'react-router'
import { Bar, BarChart, CartesianGrid, Legend, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts'
import { api } from '../api'
import { useAuth } from '../auth'
import { euros, fechaIso } from '../formato'

// Colores por serie, en orden fijo (no cambian al ocultar una). Paleta validada para daltonismo;
// el verde agua tiene poco contraste con el fondo, por eso la tabla con los mismos datos.
const SERIES = {
  ventasEfectivo: { nombre: 'Ventas en efectivo', color: '#2a78d6' },
  ventasTarjeta: { nombre: 'Ventas con tarjeta', color: '#eb6834' },
  compras: { nombre: 'Compras', color: '#1baf7a' },
}
const TINTA = '#52514e'      // texto secundario de ejes y leyenda
const CUADRICULA = '#e6e5e1' // líneas de fondo, discretas

function haceDias(n) {
  const d = new Date()
  d.setDate(d.getDate() - n)
  return fechaIso(d)
}

const ATAJOS = [
  { texto: '7 días', desde: () => haceDias(6) },
  { texto: '30 días', desde: () => haceDias(29) },
  { texto: 'Este mes', desde: () => { const d = new Date(); d.setDate(1); return fechaIso(d) } },
  { texto: 'Este año', desde: () => `${new Date().getFullYear()}-01-01` },
]

const eurosCortos = n => Number(n).toLocaleString('es-ES', {
  style: 'currency', currency: 'EUR', notation: 'compact', maximumFractionDigits: 1,
})

/** Etiqueta del periodo: «18 nov» por día, «nov 2026» por mes */
function etiqueta(inicio, agrupacion) {
  const d = new Date(`${inicio}T00:00:00`)
  return agrupacion === 'MES'
    ? d.toLocaleDateString('es-ES', { month: 'short', year: 'numeric' })
    : d.toLocaleDateString('es-ES', { day: 'numeric', month: 'short' })
}

const porcentaje = (parte, total) => (Number(total) > 0 ? Math.round((Number(parte) / Number(total)) * 100) : 0)

export default function Estadisticas() {
  const { usuario } = useAuth()
  const [desde, setDesde] = useState(() => haceDias(29))
  const [hasta, setHasta] = useState(() => fechaIso())
  const [agrupar, setAgrupar] = useState('') // '' = automático
  const [efectivo, setEfectivo] = useState(true)
  const [tarjeta, setTarjeta] = useState(true)
  const [verTabla, setVerTabla] = useState(false)
  const [resultado, setResultado] = useState(null) // { clave, datos, error }

  const esAdmin = usuario.rol === 'ADMIN'
  const fechasValidas = desde && hasta && desde <= hasta
  const params = new URLSearchParams({ desde, hasta })
  if (agrupar) params.set('agrupar', agrupar)
  const clave = params.toString()

  useEffect(() => {
    if (!esAdmin || !fechasValidas) return
    let vigente = true
    api(`/estadisticas?${clave}`)
      .then(datos => { if (vigente) setResultado({ clave, datos, error: null }) })
      .catch(e => { if (vigente) setResultado(r => ({ clave, datos: r?.datos ?? null, error: e.message })) })
    return () => { vigente = false }
  }, [clave, esAdmin, fechasValidas])

  // La API ya lo impide (403); aquí solo se evita una pantalla vacía
  if (!esAdmin) return <Navigate to="/inventario" replace />

  const datos = resultado?.datos
  const cargando = fechasValidas && resultado?.clave !== clave
  const t = datos?.totales

  // Lo que muestran las cifras según los métodos de pago marcados
  const ventasSeleccion = t ? (efectivo ? Number(t.ventasEfectivo) : 0) + (tarjeta ? Number(t.ventasTarjeta) : 0) : 0
  const numSeleccion = t ? (efectivo ? t.numVentasEfectivo : 0) + (tarjeta ? t.numVentasTarjeta : 0) : 0
  const devolucionesSeleccion = t ? (efectivo ? Number(t.devolucionesEfectivo) : 0) + (tarjeta ? Number(t.devolucionesTarjeta) : 0) : 0
  const filas = datos?.periodos.map(p => ({ ...p, etiqueta: etiqueta(p.inicio, datos.agrupacion) })) ?? []

  // Esquinas redondeadas solo arriba de cada barra: en la de ventas, la del segmento que queda encima
  const redondeo = [4, 4, 0, 0]

  return (
    <>
      <h1 className="h3 mb-3">Estadísticas</h1>

      {/* ---------- Filtros, en una fila ---------- */}
      <div className="card mb-3">
        <div className="card-body py-2">
          <div className="row g-2 align-items-end">
            <div className="col-6 col-md-2">
              <label htmlFor="desde" className="form-label small mb-1">Desde</label>
              <input id="desde" type="date" className="form-control form-control-sm" value={desde} max={hasta}
                     onChange={e => setDesde(e.target.value)} />
            </div>
            <div className="col-6 col-md-2">
              <label htmlFor="hasta" className="form-label small mb-1">Hasta</label>
              <input id="hasta" type="date" className="form-control form-control-sm" value={hasta} min={desde}
                     onChange={e => setHasta(e.target.value)} />
            </div>
            <div className="col-12 col-md-4">
              <div className="btn-group btn-group-sm flex-wrap" role="group" aria-label="Rangos rápidos">
                {ATAJOS.map(a => (
                  <button key={a.texto} type="button" className="btn btn-outline-secondary"
                          onClick={() => { setDesde(a.desde()); setHasta(fechaIso()) }}>
                    {a.texto}
                  </button>
                ))}
              </div>
            </div>
            <div className="col-6 col-md-2">
              <label htmlFor="agrupar" className="form-label small mb-1">Agrupar</label>
              <select id="agrupar" className="form-select form-select-sm" value={agrupar}
                      onChange={e => setAgrupar(e.target.value)}>
                <option value="">Automático</option>
                <option value="DIA">Por día</option>
                <option value="MES">Por mes</option>
              </select>
            </div>
            <div className="col-6 col-md-2">
              <span className="form-label small mb-1 d-block">Pagos</span>
              <div className="form-check form-check-inline">
                <input className="form-check-input" type="checkbox" id="efectivo" checked={efectivo}
                       onChange={e => setEfectivo(e.target.checked)} />
                <label className="form-check-label small" htmlFor="efectivo">Efectivo</label>
              </div>
              <div className="form-check form-check-inline me-0">
                <input className="form-check-input" type="checkbox" id="tarjeta" checked={tarjeta}
                       onChange={e => setTarjeta(e.target.checked)} />
                <label className="form-check-label small" htmlFor="tarjeta">Tarjeta</label>
              </div>
            </div>
          </div>
          {!fechasValidas && <div className="small text-danger mt-2">La fecha «desde» no puede ser posterior a «hasta».</div>}
        </div>
      </div>

      {resultado?.error && <div className="alert alert-danger">{resultado.error}</div>}
      {!datos && cargando && (
        <div className="text-center py-5"><div className="spinner-border text-secondary" role="status" /></div>
      )}

      {datos && (
        <div className={cargando ? 'opacity-50' : ''}>
          {/* ---------- Cifras del periodo ---------- */}
          <div className="row g-2 mb-3">
            <Cifra titulo="Ventas" valor={euros(ventasSeleccion)}
                   detalle={`${numSeleccion} ${numSeleccion === 1 ? 'venta' : 'ventas'} · ticket medio ${euros(numSeleccion ? ventasSeleccion / numSeleccion : 0)}`} />
            <Cifra titulo="Efectivo" color={SERIES.ventasEfectivo.color} apagada={!efectivo}
                   valor={euros(t.ventasEfectivo)}
                   detalle={`${porcentaje(t.ventasEfectivo, t.ventas)} % de las ventas · ${t.numVentasEfectivo} ventas`} />
            <Cifra titulo="Tarjeta" color={SERIES.ventasTarjeta.color} apagada={!tarjeta}
                   valor={euros(t.ventasTarjeta)}
                   detalle={`${porcentaje(t.ventasTarjeta, t.ventas)} % de las ventas · ${t.numVentasTarjeta} ventas`} />
            <Cifra titulo="Compras" color={SERIES.compras.color} valor={euros(t.compras)}
                   detalle={`${t.numCompras} ${t.numCompras === 1 ? 'compra' : 'compras'} a particulares`} />
            <Cifra titulo="Devoluciones" valor={euros(devolucionesSeleccion)} detalle="Importe devuelto a clientes" />
          </div>

          {/* ---------- Gráfica: ventas (apiladas por método) junto a compras, un solo eje en € ---------- */}
          <div className="card mb-3">
            <div className="card-body">
              <h2 className="h6 mb-1">Ventas y compras {datos.agrupacion === 'MES' ? 'por mes' : 'por día'}</h2>
              <p className="small text-muted mb-3">Las ventas y compras anuladas no cuentan.</p>
              <div style={{ width: '100%', height: 320 }}>
                <ResponsiveContainer>
                  <BarChart data={filas} margin={{ top: 4, right: 8, left: 0, bottom: 0 }} barGap={2} barCategoryGap="20%">
                    <CartesianGrid vertical={false} stroke={CUADRICULA} />
                    <XAxis dataKey="etiqueta" tick={{ fill: TINTA, fontSize: 12 }} tickLine={false}
                           axisLine={{ stroke: CUADRICULA }} minTickGap={12} />
                    <YAxis tickFormatter={eurosCortos} tick={{ fill: TINTA, fontSize: 12 }} tickLine={false}
                           axisLine={false} width={64} />
                    <Tooltip content={<Detalle efectivo={efectivo} tarjeta={tarjeta} />}
                             cursor={{ fill: 'rgba(0,0,0,0.04)' }} />
                    <Legend wrapperStyle={{ fontSize: 13, color: TINTA }} iconType="square" />
                    {efectivo && (
                      <Bar dataKey="ventasEfectivo" name={SERIES.ventasEfectivo.nombre} stackId="ventas"
                           fill={SERIES.ventasEfectivo.color} stroke="#fff" strokeWidth={2}
                           radius={tarjeta ? 0 : redondeo} maxBarSize={36} />
                    )}
                    {tarjeta && (
                      <Bar dataKey="ventasTarjeta" name={SERIES.ventasTarjeta.nombre} stackId="ventas"
                           fill={SERIES.ventasTarjeta.color} stroke="#fff" strokeWidth={2}
                           radius={redondeo} maxBarSize={36} />
                    )}
                    <Bar dataKey="compras" name={SERIES.compras.nombre} stackId="compras"
                         fill={SERIES.compras.color} stroke="#fff" strokeWidth={2}
                         radius={redondeo} maxBarSize={36} />
                  </BarChart>
                </ResponsiveContainer>
              </div>
              <button className="btn btn-link btn-sm px-0" onClick={() => setVerTabla(v => !v)} aria-expanded={verTabla}>
                {verTabla ? 'Ocultar tabla' : 'Ver tabla'}
              </button>
            </div>
          </div>

          {/* ---------- Los mismos datos en una tabla ---------- */}
          {verTabla && (
            <div className="table-responsive bg-white border rounded mb-3">
              <table className="table table-sm align-middle mb-0 small">
                <thead className="table-light">
                  <tr>
                    <th>{datos.agrupacion === 'MES' ? 'Mes' : 'Día'}</th>
                    <th className="text-end">Efectivo</th>
                    <th className="text-end">Tarjeta</th>
                    <th className="text-end">Total ventas</th>
                    <th className="text-end">Compras</th>
                    <th className="text-end">Devoluciones</th>
                  </tr>
                </thead>
                <tbody>
                  {filas.map(f => (
                    <tr key={f.inicio}>
                      <td>{f.etiqueta}</td>
                      <td className="text-end">{euros(f.ventasEfectivo)}</td>
                      <td className="text-end">{euros(f.ventasTarjeta)}</td>
                      <td className="text-end">{euros(Number(f.ventasEfectivo) + Number(f.ventasTarjeta))}</td>
                      <td className="text-end">{euros(f.compras)}</td>
                      <td className="text-end">{euros(f.devoluciones)}</td>
                    </tr>
                  ))}
                </tbody>
                <tfoot>
                  <tr className="fw-semibold">
                    <td>Total</td>
                    <td className="text-end">{euros(t.ventasEfectivo)}</td>
                    <td className="text-end">{euros(t.ventasTarjeta)}</td>
                    <td className="text-end">{euros(t.ventas)}</td>
                    <td className="text-end">{euros(t.compras)}</td>
                    <td className="text-end">{euros(t.devoluciones)}</td>
                  </tr>
                </tfoot>
              </table>
            </div>
          )}
        </div>
      )}
    </>
  )
}

/** Una cifra destacada; la marca de color identifica su serie en la gráfica */
function Cifra({ titulo, valor, detalle, color, apagada = false }) {
  return (
    <div className="col-6 col-lg">
      <div className={`card h-100 ${apagada ? 'opacity-50' : ''}`}>
        <div className="card-body py-2">
          <div className="small text-muted d-flex align-items-center gap-2">
            {color && <span style={{ width: 10, height: 10, borderRadius: 2, background: color, display: 'inline-block' }} />}
            {titulo}
          </div>
          <div className="fs-4 fw-semibold">{valor}</div>
          <div className="small text-muted">{detalle}</div>
        </div>
      </div>
    </div>
  )
}

/** Recuadro al pasar el ratón por un periodo: cada importe y el total de ventas */
function Detalle({ active, payload, label, efectivo, tarjeta }) {
  if (!active || !payload?.length) return null
  const p = payload[0].payload
  const ventas = (efectivo ? Number(p.ventasEfectivo) : 0) + (tarjeta ? Number(p.ventasTarjeta) : 0)
  const fila = (nombre, color, valor) => (
    <div className="d-flex justify-content-between gap-3">
      <span><span style={{ width: 8, height: 8, borderRadius: 2, background: color, display: 'inline-block' }} className="me-2" />{nombre}</span>
      <span className="fw-semibold">{euros(valor)}</span>
    </div>
  )
  return (
    <div className="bg-white border rounded shadow-sm p-2 small" style={{ minWidth: 200 }}>
      <div className="fw-semibold mb-1">{label}</div>
      {efectivo && fila('Efectivo', SERIES.ventasEfectivo.color, p.ventasEfectivo)}
      {tarjeta && fila('Tarjeta', SERIES.ventasTarjeta.color, p.ventasTarjeta)}
      <div className="d-flex justify-content-between gap-3 border-top mt-1 pt-1">
        <span>Total ventas</span><span className="fw-semibold">{euros(ventas)}</span>
      </div>
      {fila('Compras', SERIES.compras.color, p.compras)}
      {Number(p.devoluciones) > 0 && <div className="text-muted mt-1">Devoluciones: {euros(p.devoluciones)}</div>}
    </div>
  )
}
