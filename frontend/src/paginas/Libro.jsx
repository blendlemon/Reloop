import { useEffect, useState } from 'react'
import { Link } from 'react-router'
import { api, descargar } from '../api'
import { euros, fechaHora, fechaIso } from '../formato'

const primeroDeMes = () => { const d = new Date(); d.setDate(1); return fechaIso(d) }

/** Libro registro de objetos usados (reglas L2 y L3): solo lectura; las anulaciones y correcciones se anotan */
export default function Libro() {
  const [desde, setDesde] = useState(primeroDeMes)
  const [hasta, setHasta] = useState(() => fechaIso())
  const [resultado, setResultado] = useState(null) // { clave, entradas, error }
  const [errorCsv, setErrorCsv] = useState(null)
  const [exportando, setExportando] = useState(false)

  const fechasValidas = desde && hasta && desde <= hasta
  const clave = `desde=${desde}&hasta=${hasta}`

  useEffect(() => {
    if (!fechasValidas) return
    let vigente = true
    api(`/libro?${clave}`)
      .then(entradas => { if (vigente) setResultado({ clave, entradas, error: null }) })
      .catch(e => { if (vigente) setResultado({ clave, entradas: [], error: e.message }) })
    return () => { vigente = false }
  }, [clave, fechasValidas])

  const cargando = fechasValidas && resultado?.clave !== clave
  const entradas = resultado?.entradas ?? []

  async function exportar() {
    setErrorCsv(null)
    setExportando(true)
    try {
      await descargar(`/libro/exportacion?${clave}`, `libro-registro_${desde}_${hasta}.csv`)
    } catch (e) {
      setErrorCsv(e.message)
    } finally {
      setExportando(false)
    }
  }

  return (
    <>
      <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
        <h1 className="h3 mb-0">Libro registro</h1>
        <button className="btn btn-outline-success" onClick={exportar}
                disabled={!fechasValidas || exportando || entradas.length === 0}>
          {exportando ? 'Exportando…' : 'Exportar CSV'}
        </button>
      </div>

      {/* ---------- Periodo ---------- */}
      <div className="row g-2 align-items-end mb-3">
        <div className="col-6 col-md-3">
          <label htmlFor="desde" className="form-label small mb-1">Desde</label>
          <input id="desde" type="date" className="form-control" value={desde} max={hasta}
                 onChange={e => setDesde(e.target.value)} />
        </div>
        <div className="col-6 col-md-3">
          <label htmlFor="hasta" className="form-label small mb-1">Hasta</label>
          <input id="hasta" type="date" className="form-control" value={hasta} min={desde}
                 onChange={e => setHasta(e.target.value)} />
        </div>
        <div className="col-md-6 small text-muted">
          {fechasValidas
            ? (cargando ? 'Cargando…' : `${entradas.length} ${entradas.length === 1 ? 'entrada' : 'entradas'} en el periodo`)
            : <span className="text-danger">La fecha «desde» no puede ser posterior a «hasta».</span>}
        </div>
      </div>

      {resultado?.error && <div className="alert alert-danger">{resultado.error}</div>}
      {errorCsv && <div className="alert alert-danger">{errorCsv}</div>}

      {fechasValidas && !cargando && entradas.length === 0 && !resultado?.error && (
        <div className="alert alert-light border">No hay entradas en el libro en este periodo.</div>
      )}

      {/* ---------- Entradas (todas las columnas de L2) ---------- */}
      {entradas.length > 0 && (
        <div className={`table-responsive bg-white border rounded ${cargando ? 'opacity-50' : ''}`}>
          <table className="table table-sm align-top mb-0 small">
            <thead className="table-light">
              <tr>
                <th>Nº</th>
                <th>Fecha y hora</th>
                <th>Objeto</th>
                <th>Nº de serie</th>
                <th>Rasgos</th>
                <th className="text-end">Precio pagado</th>
                <th>Vendedor</th>
                <th>Domicilio</th>
                <th style={{ minWidth: 220 }}>Observaciones</th>
              </tr>
            </thead>
            <tbody>
              {entradas.map(e => {
                // Una entrada anulada no se borra (L3): se muestra tachada y con su anotación
                const tachado = e.anulada ? 'text-decoration-line-through text-muted' : ''
                return (
                  <tr key={e.numero}>
                    <td className="fw-semibold">
                      <span className={tachado}>{e.numero}</span>
                      {e.anulada && <div><span className="badge text-bg-secondary">Anulada</span></div>}
                    </td>
                    <td className={`text-nowrap ${tachado}`}>{fechaHora(e.fechaHora)}</td>
                    <td className={tachado}>
                      <Link to={`/articulos/${e.articuloId}`} className="text-reset">{e.descripcion}</Link>
                      <div className="text-muted">{[e.categoria, e.marca, e.modelo].filter(Boolean).join(' · ')}</div>
                    </td>
                    <td className={tachado}>{e.numeroSerie ?? '—'}</td>
                    <td className={tachado}>{e.rasgos ?? '—'}</td>
                    <td className={`text-end text-nowrap ${tachado}`}>{euros(e.precioPagado)}</td>
                    <td className={tachado}>
                      <Link to={`/vendedores/${e.vendedorId}`} className="text-reset">{e.vendedor}</Link>
                      <div className="text-muted text-nowrap">{e.tipoDocumento} {e.numeroDocumento}</div>
                    </td>
                    <td className={tachado}>{e.domicilio}</td>
                    <td>{e.observaciones ?? ''}</td>
                  </tr>
                )
              })}
            </tbody>
          </table>
        </div>
      )}
    </>
  )
}
