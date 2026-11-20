package es.reloop.libro;

import jakarta.persistence.*;
import es.reloop.comun.Cambios;
import es.reloop.compras.DatosVendedor;
import es.reloop.compras.TipoDocumento;
import es.reloop.compras.Vendedor;
import es.reloop.inventario.Articulo;
import java.time.LocalDateTime;

@Entity
@Table(name = "entrada_libro")
public class EntradaLibro {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private Long numero;

    @Column(nullable = false)
    private LocalDateTime fechaHora;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "articulo_id")
    private Articulo articulo;

    // Datos del vendedor al hacer la compra (L2). Son una copia: si el vendedor se muda después,
    // esta entrada conserva los de entonces. Solo cambian si se corrige un dato mal tomado.
    @Column(nullable = false)
    private String vendedorNombre;
    @Column(nullable = false)
    private String vendedorApellidos;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TipoDocumento vendedorTipoDocumento;
    @Column(nullable = false)
    private String vendedorNumeroDocumento;
    @Column(nullable = false)
    private String vendedorDomicilio;

    @Column(nullable = false)
    private boolean anulada;

    private String observaciones;

    protected EntradaLibro() {
    } // lo exige JPA

    public EntradaLibro(Long numero, LocalDateTime fechaHora, Articulo articulo) {
        this.numero = numero;
        this.fechaHora = fechaHora;
        this.articulo = articulo;
        this.anulada = false;
        copiarVendedor(articulo.getCompra().getVendedor());
        articulo.asignarEntradaLibro(this);
    }

    public void anular(String motivo) {
        this.anulada = true;
        anotar("Anulada: " + motivo);
    }

    /** Añade una anotación (anulación o corrección); la entrada nunca se edita ni se borra (L3). */
    public void anotar(String texto) {
        String todo = (observaciones == null) ? texto : observaciones + " | " + texto;
        observaciones = Cambios.recortar(todo, 1000); // VARCHAR(1000) en la tabla
    }

    /**
     * Un dato del vendedor estaba mal tomado. Solo se corrigen en esta entrada los campos que tenían
     * ese valor erróneo: si la compra es de antes de una mudanza, su domicilio de entonces se queda.
     * Devuelve lo que ha cambiado en esta entrada (vacío si nada), para anotarlo.
     */
    public Cambios corregirVendedor(DatosVendedor erroneos, Vendedor correcto) {
        Cambios cambios = new Cambios();
        if (vendedorNombre.equals(erroneos.nombre())) {
            vendedorNombre = cambios.campo("Nombre", vendedorNombre, correcto.getNombre());
        }
        if (vendedorApellidos.equals(erroneos.apellidos())) {
            vendedorApellidos = cambios.campo("Apellidos", vendedorApellidos, correcto.getApellidos());
        }
        if (vendedorTipoDocumento == erroneos.tipoDocumento()) {
            vendedorTipoDocumento = cambios.campo("Tipo de documento", vendedorTipoDocumento, correcto.getTipoDocumento());
        }
        if (vendedorNumeroDocumento.equals(erroneos.numeroDocumento())) {
            vendedorNumeroDocumento = cambios.campo("Número de documento", vendedorNumeroDocumento,
                    correcto.getNumeroDocumento());
        }
        if (vendedorDomicilio.equals(erroneos.domicilio())) {
            vendedorDomicilio = cambios.campo("Domicilio", vendedorDomicilio, correcto.getDomicilio());
        }
        return cambios;
    }

    private void copiarVendedor(Vendedor v) {
        this.vendedorNombre = v.getNombre();
        this.vendedorApellidos = v.getApellidos();
        this.vendedorTipoDocumento = v.getTipoDocumento();
        this.vendedorNumeroDocumento = v.getNumeroDocumento();
        this.vendedorDomicilio = v.getDomicilio();
    }

    public Long getId() {
        return id;
    }

    public Long getNumero() {
        return numero;
    }

    public LocalDateTime getFechaHora() {
        return fechaHora;
    }

    public Articulo getArticulo() {
        return articulo;
    }

    public String getVendedorNombre() {
        return vendedorNombre;
    }

    public String getVendedorApellidos() {
        return vendedorApellidos;
    }

    public TipoDocumento getVendedorTipoDocumento() {
        return vendedorTipoDocumento;
    }

    public String getVendedorNumeroDocumento() {
        return vendedorNumeroDocumento;
    }

    public String getVendedorDomicilio() {
        return vendedorDomicilio;
    }

    public boolean isAnulada() {
        return anulada;
    }

    public String getObservaciones() {
        return observaciones;
    }
}
