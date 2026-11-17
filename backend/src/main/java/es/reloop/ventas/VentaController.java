package es.reloop.ventas;

import es.reloop.comun.MotivoRequest;
import es.reloop.comun.Pagina;
import es.reloop.seguridad.UsuarioActual;
import jakarta.validation.Valid;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ventas")
public class VentaController {

    private final VentaService servicio;
    private final TicketPdf ticketPdf;
    private final UsuarioActual usuarioActual;

    public VentaController(VentaService servicio, TicketPdf ticketPdf, UsuarioActual usuarioActual) {
        this.servicio = servicio;
        this.ticketPdf = ticketPdf;
        this.usuarioActual = usuarioActual;
    }

    @GetMapping
    public Pagina<VentaDto> listar(@RequestParam(defaultValue = "0") @PositiveOrZero int pagina) {
        return servicio.listar(pagina);
    }

    @GetMapping("/{id}")
    public VentaDto detalle(@PathVariable Long id) {
        return servicio.detalle(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public VentaDto vender(@Valid @RequestBody NuevaVentaRequest req, @AuthenticationPrincipal Jwt jwt) {
        return servicio.vender(req, usuarioActual.de(jwt));
    }

    @PostMapping("/{id}/anulacion")
    @PreAuthorize("hasRole('ADMIN')")
    public VentaDto anular(@PathVariable Long id, @Valid @RequestBody MotivoRequest req,
                           @AuthenticationPrincipal Jwt jwt) {
        return servicio.anular(id, req.motivo(), usuarioActual.de(jwt));
    }

    @PostMapping("/{id}/devoluciones")
    @ResponseStatus(HttpStatus.CREATED)
    public VentaDto devolver(@PathVariable Long id, @Valid @RequestBody DevolucionRequest req,
                             @AuthenticationPrincipal Jwt jwt) {
        return servicio.devolver(id, req, usuarioActual.de(jwt));
    }

    /** inline: el navegador lo abre en una pestaña en lugar de descargarlo. */
    @GetMapping("/{id}/ticket")
    public ResponseEntity<byte[]> ticket(@PathVariable Long id) {
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=ticket-" + id + ".pdf")
                .body(ticketPdf.ticket(id));
    }
}
