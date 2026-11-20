package es.reloop.compras;

/** Por qué cambian los datos de un vendedor; decide qué pasa con el libro registro. */
public enum TipoCambioVendedor {
    /** Han cambiado de verdad (mudanza, teléfono nuevo…): sus compras anteriores conservan los datos de entonces. */
    ACTUALIZACION,
    /** Se tomó mal un dato: se corrige también en el libro de sus compras, con anotación. */
    CORRECCION
}
