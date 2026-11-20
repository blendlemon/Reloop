package es.reloop.comun;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Lista de cambios de una corrección (regla I2), con el valor anterior y el nuevo:
 * «Marca: Sonny → Sony; Modelo: — → CUH-2216A». Se usa en el historial y en el libro.
 */
public class Cambios {

    private final List<String> lista = new ArrayList<>();
    private final Set<String> campos = new HashSet<>(); // nombres de los campos que han cambiado

    /** Anota el campo si cambia y devuelve el valor nuevo. Un texto vacío cuenta como «sin valor». */
    public <T> T campo(String nombre, T anterior, T nuevo) {
        T a = normalizar(anterior);
        T n = normalizar(nuevo);
        if (!Objects.equals(a, n)) {
            lista.add("%s: %s → %s".formatted(nombre, mostrar(a), mostrar(n)));
            campos.add(nombre);
        }
        return n;
    }

    public boolean vacio() {
        return lista.isEmpty();
    }

    /** ¿Ha cambiado alguno de estos campos? Por ejemplo, los que figuran en el libro registro. */
    public boolean incluyeAlguno(String... nombres) {
        return Arrays.stream(nombres).anyMatch(campos::contains);
    }

    @Override
    public String toString() {
        return String.join("; ", lista);
    }

    /** Recorta un texto al tamaño de su columna para que la base de datos no lo rechace. */
    public static String recortar(String texto, int maximo) {
        return texto.length() <= maximo ? texto : texto.substring(0, maximo - 1) + "…";
    }

    @SuppressWarnings("unchecked")
    private static <T> T normalizar(T valor) {
        if (valor instanceof String s) {
            String limpio = s.strip();
            return limpio.isEmpty() ? null : (T) limpio;
        }
        return valor;
    }

    private static String mostrar(Object valor) {
        return valor == null ? "—" : valor.toString();
    }
}
