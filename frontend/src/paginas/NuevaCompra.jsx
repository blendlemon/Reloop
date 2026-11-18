import { useState } from 'react'
import { Link } from 'react-router'
import { api } from '../api'
import { euros } from '../formato'

const CONSERVACIONES = [
  { valor: 'COMO_NUEVO', texto: 'Como nuevo' },
  { valor: 'MUY_BUENO', texto: 'Muy bueno' },
  { valor: 'BUENO', texto: 'Bueno' },
  { valor: 'ACEPTABLE', texto: 'Aceptable' },
]

const vendedorVacio = {
  tipoDocumento: 'DNI', numeroDocumento: '', nombre: '', apellidos: '', domicilio: '', telefono: '',
}
const articuloVacio = {
  descripcion: '', categoria: '', marca: '', modelo: '', numeroSerie: '',
  rasgos: '', conservacion: 'BUENO', precioCompra: '', precioVenta: '',
}

// euros() está en ../formato

// Para la API: '' → null (campos opcionales) y precios como número
const texto = v => (v.trim() === '' ? null : v.trim())
const numero = v => (v === '' ? null : Number(v))

export default function NuevaCompra() {
  const [vendedor, setVendedor] = useState(vendedorVacio)
  const [vendedorExistente, setVendedorExistente] = useState(false) // datos bloqueados
  const [articulos, setArticulos] = useState([articuloVacio])
  const [errores, setErrores] = useState({}) // { 'vendedor.nombre': 'no debe estar vacío', ... }
  const [error, setError] = useState(null)
  const [enviando, setEnviando] = useState(false)
  const [registrada, setRegistrada] = useState(null) // la compra que devuelve la API

  const total = articulos.reduce((suma, a) => suma + (Number(a.precioCompra) || 0), 0)

  function cambiarVendedor(campo, valor) {
    setVendedor(v => ({ ...v, [campo]: valor }))
  }

  function cambiar(i, campo, valor) {
    setArticulos(prev => prev.map((a, j) => (j === i ? { ...a, [campo]: valor } : a)))
  }

  function anadir() {
    setArticulos(prev => [...prev, articuloVacio])
  }

  function quitar(i) {
    setArticulos(prev => prev.filter((_, j) => j !== i))
    setErrores({}) // los índices de los errores ya no corresponden
  }

  // Al salir del campo documento: si el vendedor existe, rellena y bloquea sus datos (regla C2)
  async function buscarVendedor() {
    const documento = vendedor.numeroDocumento.trim()
    if (!documento) return
    try {
      const v = await api(`/vendedores?documento=${encodeURIComponent(documento)}`)
      setVendedor({
        tipoDocumento: v.tipoDocumento, numeroDocumento: v.numeroDocumento, nombre: v.nombre,
        apellidos: v.apellidos, domicilio: v.domicilio, telefono: v.telefono ?? '',
      })
      setVendedorExistente(true)
    } catch (e) {
      if (e.status !== 404) setError(e.message) // 404: vendedor nuevo, se rellenan a mano
      setVendedorExistente(false)
    }
  }

  function otroVendedor() {
    setVendedor(vendedorVacio)
    setVendedorExistente(false)
  }

  async function guardar(e) {
    e.preventDefault()
    setError(null)
    setErrores({})
    setEnviando(true)
    try {
      const compra = await api('/compras', {
        method: 'POST',
        body: {
          vendedor: {
            tipoDocumento: vendedor.tipoDocumento,
            numeroDocumento: vendedor.numeroDocumento.trim(),
            nombre: vendedor.nombre.trim(),
            apellidos: vendedor.apellidos.trim(),
            domicilio: vendedor.domicilio.trim(),
            telefono: texto(vendedor.telefono),
          },
          articulos: articulos.map(a => ({
            descripcion: a.descripcion.trim(),
            categoria: a.categoria.trim(),
            marca: texto(a.marca),
            modelo: texto(a.modelo),
            numeroSerie: texto(a.numeroSerie),
            rasgos: texto(a.rasgos),
            conservacion: a.conservacion,
            precioCompra: numero(a.precioCompra),
            precioVenta: numero(a.precioVenta),
          })),
        },
      })
      setRegistrada(compra)
    } catch (err) {
      setErrores(err.campos ?? {})
      setError(err.campos ? 'Revisa los campos marcados en rojo.' : err.message)
    } finally {
      setEnviando(false)
    }
  }

  function nuevaCompra() {
    setVendedor(vendedorVacio)
    setVendedorExistente(false)
    setArticulos([articuloVacio])
    setRegistrada(null)
    setError(null)
    setErrores({})
  }

  // Props de un campo: valor, onChange y marca de error de Bootstrap (is-invalid)
  function campo(ruta, valor, onChange, extra = {}) {
    return {
      className: (extra.as === 'select' ? 'form-select' : 'form-control') + (errores[ruta] ? ' is-invalid' : ''),
      value: valor,
      onChange: e => onChange(e.target.value),
      ...extra.props,
    }
  }

  if (registrada) {
    return <CompraRegistrada compra={registrada} onNueva={nuevaCompra} />
  }

  return (
    <form onSubmit={guardar} noValidate>
      <h1 className="h3 mb-4">Nueva compra</h1>

      {error && <div className="alert alert-danger">{error}</div>}

      {/* ---------- Vendedor ---------- */}
      <div className="card mb-4">
        <div className="card-header d-flex justify-content-between align-items-center">
          <span className="fw-semibold">Vendedor</span>
          {vendedorExistente && (
            <span>
              <span className="badge text-bg-success me-2">Vendedor ya registrado</span>
              <button type="button" className="btn btn-link btn-sm p-0" onClick={otroVendedor}>Cambiar</button>
            </span>
          )}
        </div>
        <div className="card-body row g-3">
          <div className="col-sm-4 col-md-2">
            <label className="form-label">Documento</label>
            <select {...campo('vendedor.tipoDocumento', vendedor.tipoDocumento, v => cambiarVendedor('tipoDocumento', v),
              { as: 'select', props: { disabled: vendedorExistente } })}>
              <option value="DNI">DNI</option>
              <option value="NIE">NIE</option>
              <option value="PASAPORTE">Pasaporte</option>
            </select>
          </div>
          <div className="col-sm-8 col-md-4">
            <label className="form-label">Número de documento *</label>
            <input {...campo('vendedor.numeroDocumento', vendedor.numeroDocumento,
              v => cambiarVendedor('numeroDocumento', v.toUpperCase()),
              { props: { onBlur: buscarVendedor, readOnly: vendedorExistente, placeholder: '12345678Z' } })} />
            <ErrorCampo mensaje={errores["vendedor.numeroDocumento"]} />
          </div>
          <div className="col-md-6" />
          <div className="col-md-4">
            <label className="form-label">Nombre *</label>
            <input {...campo('vendedor.nombre', vendedor.nombre, v => cambiarVendedor('nombre', v),
              { props: { readOnly: vendedorExistente } })} />
            <ErrorCampo mensaje={errores["vendedor.nombre"]} />
          </div>
          <div className="col-md-8">
            <label className="form-label">Apellidos *</label>
            <input {...campo('vendedor.apellidos', vendedor.apellidos, v => cambiarVendedor('apellidos', v),
              { props: { readOnly: vendedorExistente } })} />
            <ErrorCampo mensaje={errores["vendedor.apellidos"]} />
          </div>
          <div className="col-md-8">
            <label className="form-label">Domicilio *</label>
            <input {...campo('vendedor.domicilio', vendedor.domicilio, v => cambiarVendedor('domicilio', v),
              { props: { readOnly: vendedorExistente } })} />
            <ErrorCampo mensaje={errores["vendedor.domicilio"]} />
          </div>
          <div className="col-md-4">
            <label className="form-label">Teléfono</label>
            <input {...campo('vendedor.telefono', vendedor.telefono, v => cambiarVendedor('telefono', v),
              { props: { readOnly: vendedorExistente, type: 'tel' } })} />
            <ErrorCampo mensaje={errores["vendedor.telefono"]} />
          </div>
        </div>
      </div>

      {/* ---------- Artículos ---------- */}
      <h2 className="h5 mb-3">Artículos</h2>
      {errores.articulos && <div className="alert alert-warning py-2">Añade al menos un artículo.</div>}

      {articulos.map((a, i) => {
        const r = c => `articulos[${i}].${c}` // ruta del error que devuelve la API
        return (
          <div key={i} className="card mb-3">
            <div className="card-header d-flex justify-content-between align-items-center">
              <span className="fw-semibold">Artículo {i + 1}</span>
              <button type="button" className="btn btn-outline-danger btn-sm" onClick={() => quitar(i)}
                      disabled={articulos.length === 1}>
                Quitar
              </button>
            </div>
            <div className="card-body row g-3">
              <div className="col-md-6">
                <label className="form-label">Descripción *</label>
                <input {...campo(r('descripcion'), a.descripcion, v => cambiar(i, 'descripcion', v))} />
                <ErrorCampo mensaje={errores[r('descripcion')]} />
              </div>
              <div className="col-md-3">
                <label className="form-label">Categoría *</label>
                <input {...campo(r('categoria'), a.categoria, v => cambiar(i, 'categoria', v))} />
                <ErrorCampo mensaje={errores[r('categoria')]} />
              </div>
              <div className="col-md-3">
                <label className="form-label">Conservación</label>
                <select {...campo(r('conservacion'), a.conservacion, v => cambiar(i, 'conservacion', v), { as: 'select' })}>
                  {CONSERVACIONES.map(c => <option key={c.valor} value={c.valor}>{c.texto}</option>)}
                </select>
              </div>
              <div className="col-md-4">
                <label className="form-label">Marca</label>
                <input {...campo(r('marca'), a.marca, v => cambiar(i, 'marca', v))} />
                <ErrorCampo mensaje={errores[r('marca')]} />
              </div>
              <div className="col-md-4">
                <label className="form-label">Modelo</label>
                <input {...campo(r('modelo'), a.modelo, v => cambiar(i, 'modelo', v))} />
                <ErrorCampo mensaje={errores[r('modelo')]} />
              </div>
              <div className="col-md-4">
                <label className="form-label">Número de serie</label>
                <input {...campo(r('numeroSerie'), a.numeroSerie, v => cambiar(i, 'numeroSerie', v))} />
                <ErrorCampo mensaje={errores[r('numeroSerie')]} />
              </div>
              <div className="col-md-6">
                <label className="form-label">Rasgos (señas para identificarlo)</label>
                <input {...campo(r('rasgos'), a.rasgos, v => cambiar(i, 'rasgos', v))} />
                <ErrorCampo mensaje={errores[r('rasgos')]} />
              </div>
              <div className="col-6 col-md-3">
                <label className="form-label">Precio de compra (€) *</label>
                <input {...campo(r('precioCompra'), a.precioCompra, v => cambiar(i, 'precioCompra', v),
                  { props: { type: 'number', min: 0, step: '0.01', inputMode: 'decimal' } })} />
                <ErrorCampo mensaje={errores[r('precioCompra')]} />
              </div>
              <div className="col-6 col-md-3">
                <label className="form-label">Precio de venta (€) *</label>
                <input {...campo(r('precioVenta'), a.precioVenta, v => cambiar(i, 'precioVenta', v),
                  { props: { type: 'number', min: 0, step: '0.01', inputMode: 'decimal' } })} />
                <ErrorCampo mensaje={errores[r('precioVenta')]} />
              </div>
            </div>
          </div>
        )
      })}

      <button type="button" className="btn btn-outline-primary mb-4" onClick={anadir}>+ Añadir artículo</button>

      {/* ---------- Total y envío ---------- */}
      <div className="d-flex flex-wrap justify-content-between align-items-center border-top pt-3 gap-3">
        <div className="fs-5">
          Total pagado al vendedor: <strong>{euros(total)}</strong>
          <span className="text-muted fs-6 ms-2">({articulos.length} {articulos.length === 1 ? 'artículo' : 'artículos'})</span>
        </div>
        <button type="submit" className="btn btn-primary btn-lg" disabled={enviando}>
          {enviando ? 'Registrando…' : 'Registrar compra'}
        </button>
      </div>
    </form>
  )
}

/** Resultado: los números del libro asignados a cada artículo */
function CompraRegistrada({ compra, onNueva }) {
  return (
    <>
      <div className="alert alert-success">
        <h1 className="h4 alert-heading mb-1">Compra registrada</h1>
        Vendedor: {compra.vendedor.nombre} {compra.vendedor.apellidos} ({compra.vendedor.tipoDocumento} {compra.vendedor.numeroDocumento})
      </div>

      <div className="table-responsive">
        <table className="table table-bordered bg-white align-middle">
          <thead className="table-light">
            <tr>
              <th>Nº del libro</th>
              <th>Artículo</th>
              <th className="text-end">Precio de compra</th>
              <th className="text-end">Precio de venta</th>
            </tr>
          </thead>
          <tbody>
            {compra.articulos.map(a => (
              <tr key={a.id}>
                <td><span className="badge text-bg-primary fs-6">{a.numeroLibro}</span></td>
                <td>{a.descripcion}{a.marca && <span className="text-muted"> · {a.marca}</span>}</td>
                <td className="text-end">{euros(a.precioCompra)}</td>
                <td className="text-end">{euros(a.precioVenta)}</td>
              </tr>
            ))}
          </tbody>
          <tfoot>
            <tr>
              <th colSpan={2} className="text-end">Total pagado</th>
              <th className="text-end">{euros(compra.total)}</th>
              <th />
            </tr>
          </tfoot>
        </table>
      </div>

      <div className="d-flex gap-2">
        <Link to="/inventario" className="btn btn-primary">Ir al inventario</Link>
        <button className="btn btn-outline-secondary" onClick={onNueva}>Registrar otra compra</button>
      </div>
    </>
  )
}

/** Mensaje de error de un campo (Bootstrap lo muestra bajo un input con la clase is-invalid) */
function ErrorCampo({ mensaje }) {
  return mensaje ? <div className="invalid-feedback">{mensaje}</div> : null
}
