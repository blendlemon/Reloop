// Formatos compartidos por las pantallas (en español)

export const euros = n =>
  Number(n).toLocaleString('es-ES', { style: 'currency', currency: 'EUR' })

export const fecha = iso =>
  new Date(iso).toLocaleDateString('es-ES', { day: '2-digit', month: '2-digit', year: 'numeric' })

/** Días completos desde una fecha ISO hasta hoy */
export function diasDesde(iso) {
  const ms = Date.now() - new Date(iso).getTime()
  return Math.max(0, Math.floor(ms / 86_400_000))
}

export const fechaHora = iso =>
  new Date(iso).toLocaleString('es-ES', {
    day: '2-digit', month: '2-digit', year: 'numeric', hour: '2-digit', minute: '2-digit',
  })

/** Fecha local en formato ISO (2026-11-30), la que esperan los <input type="date"> y la API */
export function fechaIso(d = new Date()) {
  const dos = n => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${dos(d.getMonth() + 1)}-${dos(d.getDate())}`
}
