package es.reloop.compras;

import es.reloop.seguridad.Usuario;
import jakarta.persistence.*;
import java.time.LocalDateTime;

/** Historial de un vendedor: cada cambio de sus datos, con el valor anterior y el nuevo. */
@Entity
@Table(name = "cambio_vendedor")
public class CambioVendedor {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "vendedor_id")
    private Vendedor vendedor;

    @Column(nullable = false)
    private LocalDateTime fechaHora;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id")
    private Usuario usuario;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TipoCambioVendedor tipo;

    @Column(nullable = false)
    private String detalle;

    protected CambioVendedor() {
    } // lo exige JPA

    public CambioVendedor(Vendedor vendedor, Usuario usuario, TipoCambioVendedor tipo, String detalle) {
        this.vendedor = vendedor;
        this.usuario = usuario;
        this.tipo = tipo;
        this.detalle = detalle;
        this.fechaHora = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public Vendedor getVendedor() {
        return vendedor;
    }

    public LocalDateTime getFechaHora() {
        return fechaHora;
    }

    public Usuario getUsuario() {
        return usuario;
    }

    public TipoCambioVendedor getTipo() {
        return tipo;
    }

    public String getDetalle() {
        return detalle;
    }
}
