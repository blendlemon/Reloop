// Paginación de Bootstrap para las respuestas Pagina<T> de la API
// ({ contenido, pagina, totalPaginas, total }). La página 0 se muestra como «1».
export default function Paginacion({ pagina, totalPaginas, onCambiar }) {
  if (totalPaginas <= 1) return null
  const primera = pagina === 0
  const ultima = pagina >= totalPaginas - 1
  return (
    <nav aria-label="Paginación">
      <ul className="pagination justify-content-center mb-0">
        <li className={`page-item ${primera ? 'disabled' : ''}`}>
          <button className="page-link" onClick={() => onCambiar(pagina - 1)} disabled={primera}>Anterior</button>
        </li>
        <li className="page-item active" aria-current="page">
          <span className="page-link">{pagina + 1} de {totalPaginas}</span>
        </li>
        <li className={`page-item ${ultima ? 'disabled' : ''}`}>
          <button className="page-link" onClick={() => onCambiar(pagina + 1)} disabled={ultima}>Siguiente</button>
        </li>
      </ul>
    </nav>
  )
}
