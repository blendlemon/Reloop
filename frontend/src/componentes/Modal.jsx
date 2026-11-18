// Modal de Bootstrap controlado por React (solo el CSS de Bootstrap, sin su JavaScript).
// Se pinta cuando el padre lo monta y se cierra con onCerrar (botón, Escape o clic fuera).
import { useEffect } from 'react'

export default function Modal({ titulo, onCerrar, onConfirmar, textoConfirmar = 'Guardar',
                                claseConfirmar = 'btn-primary', enviando = false, error, children }) {
  useEffect(() => {
    const tecla = e => { if (e.key === 'Escape') onCerrar() }
    document.addEventListener('keydown', tecla)
    return () => document.removeEventListener('keydown', tecla)
  }, [onCerrar])

  function enviar(e) {
    e.preventDefault()
    onConfirmar()
  }

  return (
    <>
      <div className="modal d-block" tabIndex={-1} role="dialog" aria-modal="true" onClick={onCerrar}>
        <div className="modal-dialog modal-dialog-centered" onClick={e => e.stopPropagation()}>
          <form className="modal-content" onSubmit={enviar}>
            <div className="modal-header">
              <h2 className="modal-title h5">{titulo}</h2>
              <button type="button" className="btn-close" aria-label="Cerrar" onClick={onCerrar} />
            </div>
            <div className="modal-body">
              {error && <div className="alert alert-danger py-2">{error}</div>}
              {children}
            </div>
            <div className="modal-footer">
              <button type="button" className="btn btn-outline-secondary" onClick={onCerrar}>Cancelar</button>
              <button type="submit" className={`btn ${claseConfirmar}`} disabled={enviando}>
                {enviando ? 'Guardando…' : textoConfirmar}
              </button>
            </div>
          </form>
        </div>
      </div>
      <div className="modal-backdrop show" />
    </>
  )
}
