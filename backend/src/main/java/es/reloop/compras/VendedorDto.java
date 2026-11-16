package es.reloop.compras;

public record VendedorDto(
        Long id,
        String nombre,
        String apellidos,
        TipoDocumento tipoDocumento,
        String numeroDocumento,
        String domicilio,
        String telefono) {

    public static VendedorDto desde(Vendedor v) {
        return new VendedorDto(v.getId(), v.getNombre(), v.getApellidos(), v.getTipoDocumento(),
                v.getNumeroDocumento(), v.getDomicilio(), v.getTelefono());
    }
}
