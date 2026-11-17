// Destino del login. La pantalla completa (filtros, tabla y paginación) es la issue
// «Pantallas Nueva compra e Inventario»; de momento solo comprueba que la sesión funciona.
import { useAuth } from '../auth'

export default function Inventario() {
  const { usuario } = useAuth()
  return (
    <>
      <h1 className="h3">Inventario</h1>
      <p className="text-muted">Sesión iniciada como {usuario.nombre} ({usuario.rol}).</p>
    </>
  )
}
