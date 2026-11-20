package es.reloop.estadisticas;

/** Cómo se agrupan los movimientos en la gráfica: un punto por día o por mes. */
public enum Agrupacion {
    DIA("day"),
    MES("month");

    private final String unidadPostgres; // argumento de date_trunc

    Agrupacion(String unidadPostgres) {
        this.unidadPostgres = unidadPostgres;
    }

    String unidadPostgres() {
        return unidadPostgres;
    }
}
