package es.reloop.compras;

import es.reloop.comun.Cambios;
import es.reloop.comun.ReglaNegocioException;
import es.reloop.inventario.Articulo;
import es.reloop.inventario.EstadoArticulo;
import es.reloop.seguridad.Usuario;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "vendedor")
public class Vendedor {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nombre;

    @Column(nullable = false)
    private String apellidos;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TipoDocumento tipoDocumento;

    @Column(nullable = false, unique = true)
    private String numeroDocumento;

    @Column(nullable = false)
    private String domicilio;

    @Column(nullable = true)
    private String telefono;

    @Column(nullable = false)
    private LocalDateTime creadoEn;

    protected Vendedor() {
    } // lo exige JPA

    public Vendedor(String nombre, String apellidos, TipoDocumento tipoDocumento, String numeroDocumento,
            String domicilio, String telefono) {
        this.nombre = nombre;
        this.apellidos = apellidos;
        this.tipoDocumento = tipoDocumento;
        this.numeroDocumento = numeroDocumento;
        this.domicilio = domicilio;
        this.telefono = telefono;
        this.creadoEn = LocalDateTime.now();
    }

    /** Campos del vendedor que figuran en el libro registro (L2). El teléfono no está. */
    public static final String[] CAMPOS_DEL_LIBRO = {
        "Nombre", "Apellidos", "Tipo de documento", "Número de documento", "Domicilio" };

    /** Cambia los datos del vendedor y devuelve qué cambió (anterior → nuevo). */
    public Cambios cambiarDatos(String nombre, String apellidos, TipoDocumento tipoDocumento, String numeroDocumento,
            String domicilio, String telefono) {
        Cambios cambios = new Cambios();
        this.nombre = cambios.campo("Nombre", this.nombre, nombre);
        this.apellidos = cambios.campo("Apellidos", this.apellidos, apellidos);
        this.tipoDocumento = cambios.campo("Tipo de documento", this.tipoDocumento, tipoDocumento);
        this.numeroDocumento = cambios.campo("Número de documento", this.numeroDocumento, numeroDocumento);
        this.domicilio = cambios.campo("Domicilio", this.domicilio, domicilio);
        this.telefono = cambios.campo("Teléfono", this.telefono, telefono);
        return cambios;
    }

    public Long getId() {
        return id;
    }

    public String getNombre() {
        return nombre;
    }

    public String getApellidos() {
        return apellidos;
    }

    public TipoDocumento getTipoDocumento() {
        return tipoDocumento;
    }

    public String getNumeroDocumento() {
        return numeroDocumento;
    }

    public String getDomicilio() {
        return domicilio;
    }

    public String getTelefono() {
        return telefono;
    }

    public LocalDateTime getCreadoEn() {
        return creadoEn;
    }
}
