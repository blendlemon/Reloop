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

// Ticket PDF: necesita el token, así que se descarga y se abre como blob
export async function abrirPdf(ruta) {
  const res = await fetch('/api' + ruta, {
    headers: { Authorization: `Bearer ${sessionStorage.getItem('token')}` },
  })
  const blob = await res.blob()
  window.open(URL.createObjectURL(blob), '_blank')
}

// Exportación CSV del libro: blob + enlace temporal con el nombre del fichero
export async function descargar(ruta, nombre) {
  const res = await fetch('/api' + ruta, {
    headers: { Authorization: `Bearer ${sessionStorage.getItem('token')}` },
  })
  const url = URL.createObjectURL(await res.blob())
  const enlace = document.createElement('a')
  enlace.href = url
  enlace.download = nombre
  enlace.click()
  URL.revokeObjectURL(url)
}
