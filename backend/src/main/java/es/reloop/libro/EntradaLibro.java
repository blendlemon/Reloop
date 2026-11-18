package es.reloop.libro;

import jakarta.persistence.*;
import es.reloop.comun.Cambios;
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

    public boolean isAnulada() {
        return anulada;
    }

    public String getObservaciones() {
        return observaciones;
    }
}
