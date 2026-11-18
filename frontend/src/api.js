// Único punto de acceso a la API: añade el token, convierte JSON y traduce los errores.
// Las pantallas no llaman a fetch directamente.
export async function api(ruta, { method = 'GET', body } = {}) {
  const token = sessionStorage.getItem('token')
  const res = await fetch('/api' + ruta, {
    method,
    headers: {
      'Content-Type': 'application/json',
      ...(token && { Authorization: `Bearer ${token}` }),
    },
    body: body ? JSON.stringify(body) : undefined,
  })
  if (res.status === 401 && token) { // token caducado o usuario desactivado
    sessionStorage.clear()
    window.location.href = '/login'
    return
  }
  if (!res.ok) {
    const problema = await res.json().catch(() => ({}))
    const error = new Error(problema.detail || `Error ${res.status}`)
    error.status = res.status
    error.campos = problema.errores // errores de validación por campo (400)
    throw error
  }
  return res.status === 204 ? null : res.json()
}

// Ticket PDF: necesita el token, así que se descarga y se abre como blob.
// La pestaña se abre en el mismo clic (si se abriera tras la descarga, el navegador
// podría bloquearla como ventana emergente) y el PDF se carga en ella al llegar.
// Quien ya abrió la pestaña en su clic (p. ej. al confirmar una venta) la pasa como segundo argumento.
export async function abrirPdf(ruta, pestana = window.open('', '_blank')) {
  try {
    const res = await fetch('/api' + ruta, {
      headers: { Authorization: `Bearer ${sessionStorage.getItem('token')}` },
    })
    if (!res.ok) throw new Error(`No se pudo abrir el ticket (error ${res.status})`)
    const url = URL.createObjectURL(await res.blob())
    if (pestana) pestana.location.href = url
    else window.location.href = url // el navegador bloqueó la pestaña: se abre en esta
  } catch (e) {
    pestana?.close()
    throw e
  }
}

// Exportación CSV del libro: blob + enlace temporal con el nombre del fichero
export async function descargar(ruta, nombre) {
  const res = await fetch('/api' + ruta, {
    headers: { Authorization: `Bearer ${sessionStorage.getItem('token')}` },
  })
  if (!res.ok) {
    const problema = await res.json().catch(() => ({}))
    throw new Error(problema.detail || `No se pudo descargar (error ${res.status})`)
  }
  const url = URL.createObjectURL(await res.blob())
  const enlace = document.createElement('a')
  enlace.href = url
  enlace.download = nombre
  enlace.click()
  URL.revokeObjectURL(url)
}
