import { useCallback, useEffect, useState } from 'react'
import { Navigate } from 'react-router'
import { api } from '../api'
import { useAuth } from '../auth'
import Modal from '../componentes/Modal'
import { useAccion } from '../useAccion'

const ROLES = { ADMIN: 'Administrador', EMPLEADO: 'Empleado' }

/** Usuarios de la tienda: los da de alta, desactiva y cambia de contraseña su administrador */
export default function Usuarios() {
  const { usuario } = useAuth()
  const [lista, setLista] = useState(null)
  const [error, setError] = useState(null)
  const [aviso, setAviso] = useState(null)
  const [modal, setModal] = useState(null) // { tipo: 'nuevo' } | { tipo: 'password', u } | { tipo: 'estado', u }

  const esAdmin = usuario.rol === 'ADMIN'
  const cargar = useCallback(
    () => api('/usuarios').then(l => { setLista(l); setError(null) }).catch(e => setError(e.message)), [])

  useEffect(() => { if (esAdmin) cargar() }, [cargar, esAdmin])

  // La API ya lo impide (403); aquí solo se evita una pantalla vacía
  if (!esAdmin) return <Navigate to="/inventario" replace />

  async function hecho(mensaje) {
    setModal(null)
    setAviso(mensaje)
    await cargar()
  }

  return (
    <>
      <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
        <h1 className="h3 mb-0">Usuarios</h1>
        <button className="btn btn-primary" onClick={() => setModal({ tipo: 'nuevo' })}>+ Nuevo usuario</button>
      </div>

      {error && <div className="alert alert-danger">{error}</div>}
      {aviso && (
        <div className="alert alert-success alert-dismissible">
          {aviso}
          <button type="button" className="btn-close" aria-label="Cerrar" onClick={() => setAviso(null)} />
        </div>
      )}
      {!lista && !error && (
        <div className="text-center py-5"><div className="spinner-border text-secondary" role="status" /></div>
      )}

      {lista && (
        <div className="table-responsive bg-white border rounded">
          <table className="table align-middle mb-0">
            <thead className="table-light">
              <tr>
                <th>Nombre</th>
                <th className="d-none d-md-table-cell">Email</th>
                <th>Rol</th>
                <th>Estado</th>
                <th />
              </tr>
            </thead>
            <tbody>
              {lista.map(u => {
                const soyYo = u.email === usuario.email
                return (
                  <tr key={u.id} className={u.activo ? '' : 'text-muted'}>
                    <td>
                      {u.nombre} {soyYo && <span className="badge text-bg-light border">Tú</span>}
                      <div className="small text-muted d-md-none">{u.email}</div>
                    </td>
                    <td className="d-none d-md-table-cell">{u.email}</td>
                    <td>{ROLES[u.rol]}</td>
                    <td>
                      {u.activo
                        ? <span className="badge text-bg-success">Activo</span>
                        : <span className="badge text-bg-secondary">Desactivado</span>}
                    </td>
                    <td className="text-end text-nowrap">
                      <button className="btn btn-sm btn-outline-secondary me-2"
                              onClick={() => setModal({ tipo: 'password', u })}>
                        Contraseña
                      </button>
                      {!soyYo && (
                        <button className={`btn btn-sm ${u.activo ? 'btn-outline-danger' : 'btn-outline-success'}`}
                                onClick={() => setModal({ tipo: 'estado', u })}>
                          {u.activo ? 'Desactivar' : 'Reactivar'}
                        </button>
                      )}
                    </td>
                  </tr>
                )
              })}
            </tbody>
          </table>
        </div>
      )}

      <p className="small text-muted mt-3">
        Los usuarios no se borran: sus compras y ventas siguen a su nombre. Un usuario desactivado no puede entrar.
      </p>

      {modal?.tipo === 'nuevo' && <NuevoUsuario onCerrar={() => setModal(null)} onHecho={hecho} />}
      {modal?.tipo === 'password' && (
        <CambiarPassword usuario={modal.u} onCerrar={() => setModal(null)} onHecho={hecho} />
      )}
      {modal?.tipo === 'estado' && (
        <CambiarEstado usuario={modal.u} onCerrar={() => setModal(null)} onHecho={hecho} />
      )}
    </>
  )
}

function NuevoUsuario({ onCerrar, onHecho }) {
  const [datos, setDatos] = useState({ nombre: '', email: '', password: '', rol: 'EMPLEADO' })
  const [errores, setErrores] = useState({})
  const { enviando, error, enviar } = useAccion()
  const cambiar = campo => e => setDatos(d => ({ ...d, [campo]: e.target.value }))
  const clase = campo => `form-control ${errores[campo] ? 'is-invalid' : ''}`

  return (
    <Modal titulo="Nuevo usuario" textoConfirmar="Crear usuario" onCerrar={onCerrar} enviando={enviando} error={error}
           onConfirmar={() => enviar(
             () => api('/usuarios', { method: 'POST', body: datos }).catch(e => { setErrores(e.campos ?? {}); throw e }),
             () => onHecho(`Usuario ${datos.email.trim().toLowerCase()} creado. Ya puede entrar con su contraseña.`))}>
      <div className="mb-3">
        <label htmlFor="u-nombre" className="form-label">Nombre</label>
        <input id="u-nombre" className={clase('nombre')} value={datos.nombre} onChange={cambiar('nombre')} required autoFocus />
        {errores.nombre && <div className="invalid-feedback">{errores.nombre}</div>}
      </div>
      <div className="mb-3">
        <label htmlFor="u-email" className="form-label">Email (para entrar)</label>
        <input id="u-email" type="email" className={clase('email')} value={datos.email} onChange={cambiar('email')}
               autoComplete="off" required />
        {errores.email && <div className="invalid-feedback">{errores.email}</div>}
      </div>
      <div className="mb-3">
        <label htmlFor="u-password" className="form-label">Contraseña inicial</label>
        <input id="u-password" type="password" className={clase('password')} value={datos.password}
               onChange={cambiar('password')} autoComplete="new-password" minLength={8} required />
        {errores.password
          ? <div className="invalid-feedback">{errores.password}</div>
          : <div className="form-text">Mínimo 8 caracteres. Comunícasela en persona.</div>}
      </div>
      <label htmlFor="u-rol" className="form-label">Rol</label>
      <select id="u-rol" className="form-select" value={datos.rol} onChange={cambiar('rol')}>
        <option value="EMPLEADO">Empleado: compras, ventas, devoluciones y consultas</option>
        <option value="ADMIN">Administrador: además, anulaciones, retiradas, correcciones y usuarios</option>
      </select>
    </Modal>
  )
}

function CambiarPassword({ usuario, onCerrar, onHecho }) {
  const [password, setPassword] = useState('')
  const { enviando, error, enviar } = useAccion()
  return (
    <Modal titulo={`Nueva contraseña para ${usuario.nombre}`} textoConfirmar="Cambiar contraseña"
           onCerrar={onCerrar} enviando={enviando} error={error}
           onConfirmar={() => enviar(
             () => api(`/usuarios/${usuario.id}/password`, { method: 'PUT', body: { password } }),
             () => onHecho(`Contraseña de ${usuario.nombre} cambiada.`))}>
      <label htmlFor="nueva-password" className="form-label">Contraseña nueva</label>
      <input id="nueva-password" type="password" className="form-control" value={password}
             onChange={e => setPassword(e.target.value)} autoComplete="new-password" minLength={8} required autoFocus />
      <div className="form-text">Mínimo 8 caracteres.</div>
    </Modal>
  )
}

function CambiarEstado({ usuario, onCerrar, onHecho }) {
  const { enviando, error, enviar } = useAccion()
  const desactivar = usuario.activo
  return (
    <Modal titulo={`${desactivar ? 'Desactivar' : 'Reactivar'} a ${usuario.nombre}`}
           textoConfirmar={desactivar ? 'Desactivar' : 'Reactivar'}
           claseConfirmar={desactivar ? 'btn-danger' : 'btn-success'}
           onCerrar={onCerrar} enviando={enviando} error={error}
           onConfirmar={() => enviar(
             () => api(`/usuarios/${usuario.id}/${desactivar ? 'desactivacion' : 'reactivacion'}`, { method: 'POST' }),
             () => onHecho(`${usuario.nombre} ${desactivar ? 'desactivado' : 'reactivado'}.`))}>
      {desactivar
        ? <p className="mb-0">No podrá entrar ni, aunque tenga una sesión abierta, registrar compras, ventas ni otros cambios. Sus compras y ventas se conservan.</p>
        : <p className="mb-0">Podrá volver a entrar con su contraseña de siempre.</p>}
    </Modal>
  )
}
