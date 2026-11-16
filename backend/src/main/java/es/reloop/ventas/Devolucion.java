package es.reloop.ventas;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import es.reloop.seguridad.Usuario;
import java.math.BigDecimal;
import es.reloop.comun.ReglaNegocioException;

@Entity
@Table(name = "devolucion")
public class Devolucion {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "linea_venta_id")
    private LineaVenta lineaVenta;

    @Column(nullable = false)
    private LocalDateTime fechaHora;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id")
    private Usuario usuario;

    @Column(nullable = false)
    private String motivo;

    @Column(nullable = false)
    private BigDecimal importe;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private DestinoDevolucion destino;

    protected Devolucion() {
    } // lo exige JPA

    public Devolucion(LineaVenta lineaVenta, Usuario usuario, String motivo, DestinoDevolucion destino) {
        if (lineaVenta.getVenta().getEstado() != EstadoVenta.COMPLETADA) {
            throw new ReglaNegocioException("No se puede devolver un artículo de una venta anulada");
        }
        if (lineaVenta.tieneDevolucion()) {
            throw new ReglaNegocioException("Este artículo ya se devolvió");
        }
        this.lineaVenta = lineaVenta;
        this.usuario = usuario;
        this.motivo = motivo;
        this.destino = destino;
        this.importe = lineaVenta.getPrecio();
        this.fechaHora = LocalDateTime.now();
        lineaVenta.registrarDevolucion(this);

        if (destino == DestinoDevolucion.EN_TIENDA) {
            lineaVenta.getArticulo().volverATienda();
        } else {
            lineaVenta.getArticulo().retirarTrasDevolucion();
        }
    }

    public Long getId() {
        return id;
    }

    public LineaVenta getLineaVenta() {
        return lineaVenta;
    }

    public LocalDateTime getFechaHora() {
        return fechaHora;
    }

    public Usuario getUsuario() {
        return usuario;
    }

    public String getMotivo() {
        return motivo;
    }

    public BigDecimal getImporte() {
        return importe;
    }

    public DestinoDevolucion getDestino() {
        return destino;
    }
}
