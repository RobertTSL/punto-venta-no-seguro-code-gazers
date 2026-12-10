package com.curso.pv.reporte;

import com.curso.pv.venta.VentaRepositorio;
import org.junit.jupiter.api.Test;

import javax.sql.DataSource;
import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Familia: XSS (reflejado, lado servidor). /api/reportes/exportar/html devuelve text/html.
 * Sin el fix, el parametro nombreCliente se copia crudo y esta prueba FALLA.
 */
class ReporteHtmlXssTest {

    @Test
    void exportarHtmlEscapaLosParametrosDelCliente() throws SQLException {
        DataSource ds = mock(DataSource.class);
        when(ds.getConnection()).thenThrow(new SQLException("sin BD en la prueba"));
        ReporteServicio servicio = new ReporteServicio(mock(VentaRepositorio.class), ds);

        String html = servicio.exportarHtml("<script>alert(1)</script>", "<img src=x onerror=alert(2)>");

        assertFalse(html.contains("<script>"), "el <script> debe salir escapado");
        assertFalse(html.contains("<img"), "el <img> debe salir escapado");
        assertTrue(html.contains("&lt;script&gt;"));
    }

    @Test
    void exportarHtmlNoFiltraElDetalleInternoDelError() throws SQLException {
        DataSource ds = mock(DataSource.class);
        when(ds.getConnection()).thenThrow(new SQLException("Access denied for user 'root'@'10.0.0.5'"));
        ReporteServicio servicio = new ReporteServicio(mock(VentaRepositorio.class), ds);

        assertFalse(servicio.exportarHtml("x", "COMPLETADA").contains("root"));
    }
}
