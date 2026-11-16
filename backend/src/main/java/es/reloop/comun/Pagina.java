package es.reloop.comun;

import org.springframework.data.domain.Page;
import java.util.List;

// Respuesta paginada propia: el JSON de Page de Spring no es estable entre versiones
public record Pagina<T>(List<T> contenido, int pagina, int totalPaginas, long total) {

    public static <T> Pagina<T> desde(Page<T> page) {
        return new Pagina<>(page.getContent(), page.getNumber(), page.getTotalPages(), page.getTotalElements());
    }
}
