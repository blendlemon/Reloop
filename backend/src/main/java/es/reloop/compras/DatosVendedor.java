package es.reloop.compras;

/** Datos del vendedor que figuran en el libro registro (L2), tal como están en un momento dado. */
public record DatosVendedor(String nombre, String apellidos, TipoDocumento tipoDocumento, String numeroDocumento,
                            String domicilio) {

    public static DatosVendedor desde(Vendedor v) {
        return new DatosVendedor(v.getNombre(), v.getApellidos(), v.getTipoDocumento(), v.getNumeroDocumento(),
                v.getDomicilio());
    }
}
