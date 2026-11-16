package es.reloop.ventas;

import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

import es.reloop.comun.ReglaNegocioException;
import es.reloop.inventario.Articulo;
import es.reloop.seguridad.Usuario;
import java.util.List;
import java.util.ArrayList;
import java.math.BigDecimal;

@Entity
@Table(name = "venta")
public class Venta {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String numeroTicket; // formato T2026-000001 (regla V4)

    @Column(nullable = false)
    private LocalDateTime fechaHora;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id")
    private Usuario usuario;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private MetodoPago metodoPago;

    @Column(nullable = false)
    private BigDecimal total;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EstadoVenta estado;

    private String motivoAnulacion;

    // Al guardar la venta se guardan también sus líneas (cascada)
    @OneToMany(mappedBy = "venta", cascade = CascadeType.PERSIST)
    private List<LineaVenta> lineas = new ArrayList<>();

    protected Venta() {
    } // lo exige JPA

    public Venta(String numeroTicket, Usuario usuario, MetodoPago metodoPago) {
        this.numeroTicket = numeroTicket;
        this.usuario = usuario;
        this.metodoPago = metodoPago;
        this.fechaHora = LocalDateTime.now();
        this.total = BigDecimal.ZERO;
        this.estado = EstadoVenta.COMPLETADA;
    }

    public LineaVenta anadirLinea(Articulo articulo, BigDecimal precio) {
        boolean repetido = lineas.stream().anyMatch(l -> l.getArticulo() == articulo);
        if (repetido) {
            throw new ReglaNegocioException("El artículo %d está repetido en la venta".formatted(articulo.getId()));
        }
        articulo.vender();
        LineaVenta linea = new LineaVenta(this, articulo, precio);
        lineas.add(linea);
        total = total.add(precio);
        return linea;
    }

    public void anular(String motivo) {
        if (estado != EstadoVenta.COMPLETADA) {
            throw new ReglaNegocioException("La venta %s ya estaba anulada".formatted(numeroTicket));
        }
        if (!fechaHora.toLocalDate().equals(LocalDate.now())) {
            throw new ReglaNegocioException("Solo se pueden anular ventas del mismo día; registra una devolución");
        }
        if (lineas.stream().anyMatch(LineaVenta::tieneDevolucion)) {
            throw new ReglaNegocioException(
                    "La venta %s tiene devoluciones y no se puede anular".formatted(numeroTicket));
        }
        lineas.forEach(l -> l.getArticulo().volverATienda());
        estado = EstadoVenta.ANULADA;
        motivoAnulacion = motivo;
    }

    public Long getId() {
        return id;
    }

    public String getNumeroTicket() {
        return numeroTicket;
    }

    public LocalDateTime getFechaHora() {
        return fechaHora;
    }

    public Usuario getUsuario() {
        return usuario;
    }

    public MetodoPago getMetodoPago() {
        return metodoPago;
    }

    public BigDecimal getTotal() {
        return total;
    }

    public EstadoVenta getEstado() {
        return estado;
    }

    public String getMotivoAnulacion() {
        return motivoAnulacion;
    }

    public List<LineaVenta> getLineas() {
        return lineas;
    }
}
