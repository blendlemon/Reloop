import { useState } from 'react'

/**
 * Envía una acción de un modal a la API y gestiona su estado (enviando y error).
 * enviar(peticion, alTerminar): si la petición va bien, llama a alTerminar; si falla, guarda el error.
 */
export function useAccion() {
  const [enviando, setEnviando] = useState(false)
  const [error, setError] = useState(null)
  async function enviar(peticion, alTerminar) {
    setEnviando(true)
    setError(null)
    try {
      await peticion()
      await alTerminar()
    } catch (e) {
      setError(e.campos ? Object.values(e.campos).join('. ') : e.message)
    } finally {
      setEnviando(false)
    }
  }
  return { enviando, error, enviar }
}
