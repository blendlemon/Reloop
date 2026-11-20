// Estados de un artículo (apartado 3.2): texto para la interfaz y color de Bootstrap
export const ESTADOS = {
  EN_TIENDA: { texto: 'En tienda', clase: 'text-bg-success' },
  VENDIDO: { texto: 'Vendido', clase: 'text-bg-primary' },
  RETIRADO: { texto: 'Retirado', clase: 'text-bg-warning' },
  ANULADO: { texto: 'Anulado', clase: 'text-bg-secondary' },
}

export const CONSERVACIONES = {
  COMO_NUEVO: 'Como nuevo',
  MUY_BUENO: 'Muy bueno',
  BUENO: 'Bueno',
  ACEPTABLE: 'Aceptable',
}

// Motivos de retirada (regla I3), los mismos que el enum MotivoRetirada del backend
export const MOTIVOS_RETIRADA = {
  DETERIORO: 'Deterioro',
  PERDIDA_ROBO: 'Pérdida o robo',
  INTERVENCION_POLICIAL: 'Intervención policial',
  DONACION: 'Donación',
  OTRO: 'Otro',
}

// Movimientos del historial: texto y color del punto en la línea de tiempo
export const MOVIMIENTOS = {
  ALTA: { texto: 'Alta por compra', color: 'success' },
  CAMBIO_PRECIO: { texto: 'Cambio de precio', color: 'info' },
  VENTA: { texto: 'Venta', color: 'primary' },
  DEVOLUCION: { texto: 'Devolución', color: 'warning' },
  ANULACION_VENTA: { texto: 'Anulación de venta', color: 'danger' },
  ANULACION_COMPRA: { texto: 'Anulación de compra', color: 'danger' },
  RETIRADA: { texto: 'Retirada', color: 'warning' },
  REACTIVACION: { texto: 'Reactivación', color: 'success' },
  CORRECCION: { texto: 'Corrección', color: 'secondary' },
}

export const ESTADOS_VENTA = {
  COMPLETADA: { texto: 'Completada', clase: 'text-bg-success' },
  ANULADA: { texto: 'Anulada', clase: 'text-bg-secondary' },
}

export const METODOS_PAGO = { EFECTIVO: 'Efectivo', TARJETA: 'Tarjeta' }

// Destino de un artículo devuelto (regla D1)
export const DESTINOS_DEVOLUCION = {
  EN_TIENDA: 'Vuelve a la tienda (se puede revender)',
  RETIRADO: 'Se retira (no se puede revender)',
}

// Por qué cambian los datos de un vendedor: decide qué pasa con el libro registro
export const TIPOS_CAMBIO_VENDEDOR = {
  ACTUALIZACION: {
    texto: 'Ha cambiado',
    ayuda: 'Se ha mudado, tiene teléfono nuevo… Sus compras anteriores conservan en el libro los datos de entonces.',
    clase: 'text-bg-info',
  },
  CORRECCION: {
    texto: 'Se tomó mal',
    ayuda: 'El dato era incorrecto desde el principio. Se corrige también en el libro de todas sus compras, con una anotación.',
    clase: 'text-bg-warning',
  },
}
