import { useCallback, useEffect, useState } from 'react'
import { Link, useParams } from 'react-router'
import { api } from '../api'
import { useAuth } from '../auth'
import Campo from '../componentes/Campo'
import Modal from '../componentes/Modal'
import { TIPOS_CAMBIO_VENDEDOR } from '../estados'
import { euros, fechaHora } from '../formato'
import { useAccion } from '../useAccion'

/** Ficha del vendedor: datos, compras e historial de cambios; el administrador edita sus datos */
export default function Vendedor() {
  const { id } = useParams()
  const { usuario } = useAuth()
  const [ficha, setFicha] = useState(null) // { vendedor, compras, cambios }
  const [error, setError] = useState(null)
  const [editando, setEditando] = useState(false)
  const [aviso, setAviso] = useState(null)

  const cargar = useCallback(
    () => api(`/vendedores/${id}`).then(f => { setFicha(f); setError(null) }).catch(e => setError(e.message)),
    [id])

  useEffect(() => { cargar() }, [cargar])

  async function hecho(mensaje) {
    setEditando(false)
    setAviso(mensaje)
    await cargar()
  }

  if (!ficha) {
    return error
      ? <><div className="alert alert-danger">{error}</div><Link to="/vendedores">← Volver a vendedores</Link></>
      : <div className="text-center py-5"><div className="spinner-border text-secondary" role="status" /></div>
  }

  const v = ficha.vendedor
  const total = ficha.compras.filter(c => c.estado === 'REGISTRADA').reduce((s, c) => s + Number(c.total), 0)

  return (
    <>
      <Link to="/vendedores" className="text-decoration-none small">← Vendedores</Link>

      <div className="d-flex flex-wrap justify-content-between align-items-start gap-2 mt-2 mb-3">
        <div>
          <h1 className="h3 mb-1">{v.nombre} {v.apellidos}</h1>
          <span className="text-muted">{v.tipoDocumento} {v.numeroDocumento}</span>
        </div>
        {usuario.rol === 'ADMIN' && (
          <button className="btn btn-outline-primary" onClick={() => setEditando(true)}>Editar datos</button>
        )}
      </div>

      {aviso && (
        <div className="alert alert-success alert-dismissible">
          {aviso}
          <button type="button" className="btn-close" aria-label="Cerrar" onClick={() => setAviso(null)} />
        </div>
      )}

      <div className="row g-4">
        <div className="col-lg-5">
          {/* ---------- Datos ---------- */}
          <div className="card mb-3">
            <div className="card-body">
              <dl className="row mb-0 small">
                <dt className="col-4 fw-normal text-muted">Domicilio</dt><dd className="col-8">{v.domicilio}</dd>
                <dt className="col-4 fw-normal text-muted">Teléfono</dt><dd className="col-8">{v.telefono ?? '—'}</dd>
                <dt className="col-4 fw-normal text-muted">Compras</dt>
                <dd className="col-8 mb-0">{ficha.compras.length} · {euros(total)} pagados</dd>
              </dl>
            </div>
          </div>

          {/* ---------- Historial de cambios ---------- */}
          <h2 className="h6">Cambios en sus datos</h2>
          {ficha.cambios.length === 0 ? (
            <p className="small text-muted">Sus datos no han cambiado desde el alta.</p>
          ) : (
            <ul className="list-group small mb-3">
              {ficha.cambios.map(c => {
                const tipo = TIPOS_CAMBIO_VENDEDOR[c.tipo]
                return (
                  <li key={c.id} className="list-group-item">
                    <span className={`badge ${tipo.clase} me-2`}>{tipo.texto}</span>
                    {c.detalle}
                    <div className="text-muted">{fechaHora(c.fechaHora)} · {c.usuario}</div>
                  </li>
                )
              })}
            </ul>
          )}
        </div>

        {/* ---------- Compras ---------- */}
        <div className="col-lg-7">
          <h2 className="h6">Compras</h2>
          <div className="table-responsive bg-white border rounded">
            <table className="table table-sm align-top mb-0 small">
              <thead className="table-light">
                <tr><th>Nº</th><th>Fecha</th><th>Artículos</th><th className="text-end">Pagado</th></tr>
              </thead>
              <tbody>
                {ficha.compras.map(c => (
                  <tr key={c.id} className={c.estado === 'ANULADA' ? 'text-muted' : ''}>
                    <td>
                      {c.id}
                      {c.estado === 'ANULADA' && <div><span className="badge text-bg-secondary">Anulada</span></div>}
                    </td>
                    <td className="text-nowrap">{fechaHora(c.fechaHora)}</td>
                    <td>
                      {c.articulos.map(a => (
                        <div key={a.id}>
                          <span className="text-muted">libro nº {a.numeroLibro}</span>{' '}
                          <Link to={`/articulos/${a.id}`} className="text-reset">{a.descripcion}</Link>
                        </div>
                      ))}
                    </td>
                    <td className="text-end text-nowrap">{euros(c.total)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      </div>

      {editando && <EditarVendedor vendedor={v} onCerrar={() => setEditando(false)} onHecho={hecho} />}
    </>
  )
}

/** Administrador: cambia los datos indicando si han cambiado de verdad o si se tomaron mal */
function EditarVendedor({ vendedor, onCerrar, onHecho }) {
  const [datos, setDatos] = useState({
    nombre: vendedor.nombre, apellidos: vendedor.apellidos, tipoDocumento: vendedor.tipoDocumento,
    numeroDocumento: vendedor.numeroDocumento, domicilio: vendedor.domicilio, telefono: vendedor.telefono ?? '',
    tipo: 'ACTUALIZACION', motivo: '',
  })
  const [errores, setErrores] = useState({})
  const { enviando, error, enviar } = useAccion()
  const cambiar = campo => valor => setDatos(d => ({ ...d, [campo]: valor }))

  return (
    <Modal titulo="Editar datos del vendedor" textoConfirmar="Guardar cambios"
           onCerrar={onCerrar} enviando={enviando} error={error}
           onConfirmar={() => enviar(
             () => api(`/vendedores/${vendedor.id}`, {
               method: 'PATCH', body: { ...datos, telefono: datos.telefono.trim() || null },
             }).catch(e => { setErrores(e.campos ?? {}); throw e }),
             () => onHecho(datos.tipo === 'CORRECCION'
               ? 'Datos corregidos. Si el dato figura en el libro, se ha corregido en sus compras con una anotación.'
               : 'Datos actualizados. Sus compras anteriores conservan en el libro los datos de entonces.'))}>
      <div className="row g-2">
        <div className="col-5"><Campo id="v-nombre" etiqueta="Nombre" valor={datos.nombre} onChange={cambiar('nombre')} error={errores.nombre} /></div>
        <div className="col-7"><Campo id="v-apellidos" etiqueta="Apellidos" valor={datos.apellidos} onChange={cambiar('apellidos')} error={errores.apellidos} /></div>
        <div className="col-5">
          <label htmlFor="v-tipo-doc" className="form-label small mb-1">Documento</label>
          <select id="v-tipo-doc" className="form-select form-select-sm mb-2" value={datos.tipoDocumento}
                  onChange={e => cambiar('tipoDocumento')(e.target.value)}>
            <option value="DNI">DNI</option>
            <option value="NIE">NIE</option>
            <option value="PASAPORTE">Pasaporte</option>
          </select>
        </div>
        <div className="col-7"><Campo id="v-numero" etiqueta="Número" valor={datos.numeroDocumento} onChange={cambiar('numeroDocumento')} error={errores.numeroDocumento} /></div>
      </div>
      <Campo id="v-domicilio" etiqueta="Domicilio" valor={datos.domicilio} onChange={cambiar('domicilio')} error={errores.domicilio} />
      <Campo id="v-telefono" etiqueta="Teléfono" valor={datos.telefono} onChange={cambiar('telefono')} error={errores.telefono} type="tel" />

      <fieldset className="mt-3">
        <legend className="form-label small mb-1">¿Por qué cambia?</legend>
        {Object.entries(TIPOS_CAMBIO_VENDEDOR).map(([valor, t]) => (
          <div key={valor} className="form-check mb-1">
            <input className="form-check-input" type="radio" name="tipo" id={`tipo-${valor}`}
                   checked={datos.tipo === valor} onChange={() => cambiar('tipo')(valor)} />
            <label className="form-check-label small" htmlFor={`tipo-${valor}`}>
              <strong>{t.texto}.</strong> <span className="text-muted">{t.ayuda}</span>
            </label>
          </div>
        ))}
      </fieldset>
      <Campo id="v-motivo" etiqueta="Motivo *" valor={datos.motivo} onChange={cambiar('motivo')} error={errores.motivo}
             placeholder={datos.tipo === 'CORRECCION' ? 'Por ejemplo: número de la calle mal copiado' : 'Por ejemplo: se ha mudado'}
             required />
    </Modal>
  )
}
