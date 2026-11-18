import { ESTADOS } from '../estados'

// Etiqueta de color para el estado de un artículo
export default function EstadoArticulo({ estado }) {
  const e = ESTADOS[estado] ?? { texto: estado, clase: 'text-bg-light' }
  return <span className={`badge ${e.clase}`}>{e.texto}</span>
}
