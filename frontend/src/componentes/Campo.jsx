/** Campo de texto de un formulario en un modal, con su error si la API lo rechaza */
export default function Campo({ id, etiqueta, valor, onChange, error, ...props }) {
  return (
    <div className="mb-2">
      <label htmlFor={id} className="form-label small mb-1">{etiqueta}</label>
      <input id={id} className={`form-control form-control-sm ${error ? 'is-invalid' : ''}`}
             value={valor ?? ''} onChange={e => onChange(e.target.value)} {...props} />
      {error && <div className="invalid-feedback">{error}</div>}
    </div>
  )
}
