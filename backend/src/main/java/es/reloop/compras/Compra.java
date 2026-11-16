package es.reloop.compras;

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
@Table(name = "compra")
public class Compra {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private LocalDateTime fechaHora;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "vendedor_id")
    private Vendedor vendedor;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id")
    private Usuario usuario;

    @Column(nullable = false)
    private BigDecimal total;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EstadoCompra estado;

    private String motivoAnulacion;

    // Al guardar la compra se guardan también sus artículos (cascada)
    @OneToMany(mappedBy = "compra", cascade = CascadeType.PERSIST)
    private List<Articulo> articulos = new ArrayList<>();

    protected Compra() {
    } // lo exige JPA

    public Compra(Vendedor vendedor, Usuario usuario) {
        this.vendedor = vendedor;
        this.usuario = usuario;
        this.fechaHora = LocalDateTime.now();
        this.total = BigDecimal.ZERO;
        this.estado = EstadoCompra.REGISTRADA;
    }

    public void anadirArticulo(Articulo articulo) {
        articulos.add(articulo);
        total = total.add(articulo.getPrecioCompra());
    }

    public void anular(String motivo) {
        if (estado == EstadoCompra.ANULADA) {
            throw new ReglaNegocioException("La compra %d ya estaba anulada".formatted(id));
        }
        boolean algunoNoDisponbible = articulos.stream()
                .anyMatch(a -> a.getEstado() != EstadoArticulo.EN_TIENDA);
        if (algunoNoDisponbible) {
            throw new ReglaNegocioException(
                    "No se puede anular la compra %d: algún artículo ya no está en tienda".formatted(id));
        }
        articulos.forEach(Articulo::anular);
        estado = EstadoCompra.ANULADA;
        motivoAnulacion = motivo;
    }

    public Long getId() {
        return id;
    }

    public LocalDateTime getFechaHora() {
        return fechaHora;
    }

    public Vendedor getVendedor() {
        return vendedor;
    }

    public Usuario getUsuario() {
        return usuario;
    }

    public BigDecimal getTotal() {
        return total;
    }

    public EstadoCompra getEstado() {
        return estado;
    }

    public String getMotivoAnulacion() {
        return motivoAnulacion;
    }

    public List<Articulo> getArticulos() {
        return articulos;
    }
}
