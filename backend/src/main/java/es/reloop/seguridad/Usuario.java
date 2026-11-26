package es.reloop.seguridad;

import es.reloop.seguridad.Usuario;
import jakarta.persistence.*;

@Entity
@Table(name = "usuario")
public class Usuario {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nombre;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String passwordHash; // nunca la contraseña en claro: hash BCrypt

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Rol rol;

    @Column(nullable = false)
    private boolean activo;

    // Va dentro del token (claim «sv»). Al desactivar o cambiar la contraseña sube, y todos los
    // tokens emitidos antes dejan de valer (ValidadorSesion), aunque no hayan caducado.
    @Column(nullable = false)
    private int versionSesion;

    protected Usuario() {
    } // lo exige JPA

    public Usuario(String nombre, String email, String passwordHash, Rol rol) {
        this.nombre = nombre;
        this.email = email;
        this.passwordHash = passwordHash;
        this.rol = rol;
        this.activo = true;
    }

    public Long getId() {
        return id;
    }

    public String getNombre() {
        return nombre;
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public Rol getRol() {
        return rol;
    }

    public boolean isActivo() {
        return activo;
    }

    public int getVersionSesion() {
        return versionSesion;
    }

    // Un usuario no se borra: tiene compras y ventas a su nombre. Se desactiva y deja de poder entrar.
    // Sus sesiones abiertas se cierran: si después se le reactiva, tendrá que volver a entrar.
    public void desactivar() {
        this.activo = false;
        this.versionSesion++;
    }

    public void reactivar() {
        this.activo = true;
    }

    /** Con la contraseña nueva se cierran las sesiones abiertas con la anterior. */
    public void cambiarPassword(String passwordHash) {
        this.passwordHash = passwordHash;
        this.versionSesion++;
    }
}
