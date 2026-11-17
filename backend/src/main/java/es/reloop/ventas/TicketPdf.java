package es.reloop.ventas;

import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import es.reloop.comun.NoEncontradoException;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Genera el ticket de una venta en PDF (OpenPDF 2.2.x usa los paquetes com.lowagie.*). */
@Component
public class TicketPdf {

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final Font NORMAL = new Font(Font.HELVETICA, 8);
    private static final Font NEGRITA = new Font(Font.HELVETICA, 8, Font.BOLD);
    private static final Font AVISO = new Font(Font.HELVETICA, 14, Font.BOLD);

    private final VentaRepository ventas;

    public TicketPdf(VentaRepository ventas) {
        this.ventas = ventas;
    }

    /** readOnly: hace falta una transacción abierta para leer las líneas y los artículos (perezosos). */
    @Transactional(readOnly = true)
    public byte[] ticket(Long ventaId) {
        Venta venta = ventas.findById(ventaId)
                .orElseThrow(() -> new NoEncontradoException("Venta " + ventaId));

        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        Document doc = new Document(new Rectangle(226, 600), 10, 10, 10, 10); // ~80 mm de ancho
        PdfWriter.getInstance(doc, salida);
        doc.open();

        doc.add(new Paragraph("RELOOP · Tienda de demostración", NEGRITA));
        doc.add(new Paragraph("Ticket " + venta.getNumeroTicket() + " · " + formato(venta.getFechaHora()), NORMAL));
        if (venta.getEstado() == EstadoVenta.ANULADA) {
            Paragraph anulada = new Paragraph("ANULADA", AVISO);
            anulada.setAlignment(Element.ALIGN_CENTER);
            doc.add(anulada);
        }
        doc.add(new Paragraph(" ", NORMAL));

        PdfPTable tabla = new PdfPTable(new float[] {3, 1});
        tabla.setWidthPercentage(100);
        for (LineaVenta l : venta.getLineas()) {
            tabla.addCell(celda(l.getArticulo().getDescripcion(), Element.ALIGN_LEFT));
            tabla.addCell(celda(euros(l.getPrecio()), Element.ALIGN_RIGHT));
        }
        doc.add(tabla);

        doc.add(new Paragraph("TOTAL (IVA incluido): " + euros(venta.getTotal()), NEGRITA));
        doc.add(new Paragraph("Pago: " + venta.getMetodoPago(), NORMAL));
        doc.add(new Paragraph("Justificante sin validez fiscal (demo).", NORMAL));
        doc.close();
        return salida.toByteArray();
    }

    private static PdfPCell celda(String texto, int alineacion) {
        PdfPCell celda = new PdfPCell(new Phrase(texto, NORMAL));
        celda.setBorder(Rectangle.NO_BORDER);
        celda.setHorizontalAlignment(alineacion);
        return celda;
    }

    private static String formato(LocalDateTime fechaHora) {
        return fechaHora.format(FECHA);
    }

    private static String euros(BigDecimal importe) {
        return "%.2f €".formatted(importe); // 2 decimales; el separador sigue el idioma del sistema
    }
}
