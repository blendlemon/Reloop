package es.reloop.inventario;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import es.reloop.seguridad.Usuario;

@Entity
@Table(name = "movimiento")
public class Movimiento {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "articulo_id")
    private Articulo articulo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TipoMovimiento tipo;

    @Column(nullable = false)
    private LocalDateTime fechaHora;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id")
    private Usuario usuario;

    private String detalle;

    protected Movimiento() {
    } // lo exige JPA

    public Movimiento(Articulo articulo, TipoMovimiento tipo, Usuario usuario, String detalle) {
        this.articulo = articulo;
        this.tipo = tipo;
        this.usuario = usuario;
        this.detalle = detalle;
        this.fechaHora = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public Articulo getArticulo() {
        return articulo;
    }

    public TipoMovimiento getTipo() {
        return tipo;
    }

    public LocalDateTime getFechaHora() {
        return fechaHora;
    }

    public Usuario getUsuario() {
        return usuario;
    }

    public String getDetalle() {
        return detalle;
    }
}
