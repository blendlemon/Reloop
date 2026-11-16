package es.reloop.ventas;

import jakarta.persistence.*;
import es.reloop.inventario.Articulo;
import java.math.BigDecimal;

@Entity
@Table(name = "linea_venta")
public class LineaVenta {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "venta_id")
    private Venta venta;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "articulo_id")
    private Articulo articulo;

    @Column(nullable = false)
    private BigDecimal precio;

    // Lado inverso: la columna linea_venta_id está en la tabla devolucion
    @OneToOne(mappedBy = "lineaVenta", fetch = FetchType.LAZY)
    private Devolucion devolucion;

    protected LineaVenta() {
    } // lo exige JPA

    LineaVenta(Venta venta, Articulo articulo, BigDecimal precio) { // solo la crea Venta
        this.venta = venta;
        this.articulo = articulo;
        this.precio = precio;
    }

    public boolean tieneDevolucion() {
        return devolucion != null;
    }

    void registrarDevolucion(Devolucion devolucion) { // lo llama Devolucion al crearse
        this.devolucion = devolucion;
    }

    public Long getId() {
        return id;
    }

    public Venta getVenta() {
        return venta;
    }

    public Articulo getArticulo() {
        return articulo;
    }

    public BigDecimal getPrecio() {
        return precio;
    }

    public Devolucion getDevolucion() {
        return devolucion;
    }
}
