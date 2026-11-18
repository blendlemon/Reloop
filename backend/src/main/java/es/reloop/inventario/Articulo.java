package es.reloop.inventario;

import es.reloop.comun.Cambios;
import es.reloop.comun.ReglaNegocioException;
import es.reloop.compras.Compra;
import es.reloop.libro.EntradaLibro;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "articulo")
public class Articulo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "compra_id")
    private Compra compra;

    @Column(nullable = false)
    private String descripcion;
    @Column(nullable = false)
    private String categoria;
    private String marca;
    private String modelo;
    private String numeroSerie;
    private String rasgos;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Conservacion conservacion;

    @Column(nullable = false)
    private BigDecimal precioCompra;
    @Column(nullable = false)
    private BigDecimal precioVenta;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EstadoArticulo estado;

    @Column(nullable = false)
    private LocalDateTime fechaAlta;

    @Version // bloqueo optimista: regla V5
    private Long version;

    // Lado inverso: la columna articulo_id está en la tabla entrada_libro
    @OneToOne(mappedBy = "articulo", fetch = FetchType.LAZY)
    private EntradaLibro entradaLibro;

    protected Articulo() {
    } // lo exige JPA

    public Articulo(Compra compra, String descripcion, String categoria, String marca, String modelo,
            String numeroSerie, String rasgos, Conservacion conservacion,
            BigDecimal precioCompra, BigDecimal precioVenta) {
        this.compra = compra;
        this.descripcion = descripcion;
        this.categoria = categoria;
        this.marca = marca;
        this.modelo = modelo;
        this.numeroSerie = numeroSerie;
        this.rasgos = rasgos;
        this.conservacion = conservacion;
        this.precioCompra = precioCompra;
        this.precioVenta = precioVenta;
        this.estado = EstadoArticulo.EN_TIENDA;
        this.fechaAlta = LocalDateTime.now();
    }

    public void vender() {
        exigirEstado(EstadoArticulo.EN_TIENDA, "vender");
        estado = EstadoArticulo.VENDIDO;
    }

    public void volverATienda() { // anulación de venta o devolución apta
        exigirEstado(EstadoArticulo.VENDIDO, "devolver");
        estado = EstadoArticulo.EN_TIENDA;
    }

    public void retirarTrasDevolucion() { // devolución no apta
        exigirEstado(EstadoArticulo.VENDIDO, "retirar tras devolución");
        estado = EstadoArticulo.RETIRADO;
    }

    public void retirar() {
        exigirEstado(EstadoArticulo.EN_TIENDA, "retirar");
        estado = EstadoArticulo.RETIRADO;
    }

    public void reactivar() {
        exigirEstado(EstadoArticulo.RETIRADO, "reactivar");
        estado = EstadoArticulo.EN_TIENDA;
    }

    public void anular() {
        exigirEstado(EstadoArticulo.EN_TIENDA, "anular");
        estado = EstadoArticulo.ANULADO;
    }

    public BigDecimal cambiarPrecio(BigDecimal nuevo) {
        exigirEstado(EstadoArticulo.EN_TIENDA, "cambiar el precio");
        BigDecimal anterior = precioVenta;
        precioVenta = nuevo;
        return anterior;
    }

    /**
     * Regla I2: corrige los datos descriptivos y devuelve qué cambió (anterior → nuevo).
     * Los precios y el estado no se tocan aquí: tienen sus propias operaciones.
     */
    public Cambios corregir(String descripcion, String categoria, String marca, String modelo,
            String numeroSerie, String rasgos, Conservacion conservacion) {
        if (estado == EstadoArticulo.ANULADO) {
            throw new ReglaNegocioException("No se puede corregir: el artículo %d está ANULADO".formatted(id));
        }
        Cambios cambios = new Cambios();
        this.descripcion = cambios.campo("Descripción", this.descripcion, descripcion);
        this.categoria = cambios.campo("Categoría", this.categoria, categoria);
        this.marca = cambios.campo("Marca", this.marca, marca);
        this.modelo = cambios.campo("Modelo", this.modelo, modelo);
        this.numeroSerie = cambios.campo("Número de serie", this.numeroSerie, numeroSerie);
        this.rasgos = cambios.campo("Rasgos", this.rasgos, rasgos);
        this.conservacion = cambios.campo("Conservación", this.conservacion, conservacion);
        return cambios;
    }

    private void exigirEstado(EstadoArticulo esperado, String accion) {
        if (estado != esperado) {
            throw new ReglaNegocioException("No se puede %s: el artículo %d está %s".formatted(accion, id, estado));
        }
    }

    // getters

    public Long getId() {
        return id;
    }

    public Compra getCompra() {
        return compra;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public String getCategoria() {
        return categoria;
    }

    public String getMarca() {
        return marca;
    }

    public String getModelo() {
        return modelo;
    }

    public String getNumeroSerie() {
        return numeroSerie;
    }

    public String getRasgos() {
        return rasgos;
    }

    public Conservacion getConservacion() {
        return conservacion;
    }

    public BigDecimal getPrecioCompra() {
        return precioCompra;
    }

    public BigDecimal getPrecioVenta() {
        return precioVenta;
    }

    public EstadoArticulo getEstado() {
        return estado;
    }

    public LocalDateTime getFechaAlta() {
        return fechaAlta;
    }

    public Long getVersion() {
        return version;
    }

    public EntradaLibro getEntradaLibro() {
        return entradaLibro;
    }

    /** Lo llama EntradaLibro al crearse, para que los dos lados de la relación coincidan en memoria. */
    public void asignarEntradaLibro(EntradaLibro entrada) {
        this.entradaLibro = entrada;
    }
}
