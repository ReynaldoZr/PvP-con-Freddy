package clinica.cobros;

import clinica.database.JPAUtil;
import jakarta.persistence.EntityManager;
import net.sf.jasperreports.engine.JRException;
import net.sf.jasperreports.engine.JasperCompileManager;
import net.sf.jasperreports.engine.JasperExportManager;
import net.sf.jasperreports.engine.JasperFillManager;
import net.sf.jasperreports.engine.JasperPrint;
import net.sf.jasperreports.engine.JasperReport;
import org.hibernate.Session;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Date;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Compila y exporta a PDF el reporte JasperReports de cobros del día.
 */
public class ReporteCobrosService {

    private static final String RUTA_JRXML = "/reportes/cobros_del_dia.jrxml";
    private static final String RUTA_LOGO = "/clinica/clinicare-logo-completo.png";

    private static volatile JasperReport reporteCompilado;

    /**
     * Compila el diseño .jrxml desde el classpath (con caché en memoria).
     */
    public static JasperReport obtenerReporteCompilado() {
        if (reporteCompilado != null) {
            return reporteCompilado;
        }
        synchronized (ReporteCobrosService.class) {
            if (reporteCompilado == null) {
                try (InputStream jrxmlStream = ReporteCobrosService.class.getResourceAsStream(RUTA_JRXML)) {
                    if (jrxmlStream == null) {
                        throw new IllegalStateException("No se encontró el diseño del reporte: " + RUTA_JRXML);
                    }
                    reporteCompilado = JasperCompileManager.compileReport(jrxmlStream);
                } catch (IOException | JRException ex) {
                    throw new IllegalStateException("No se pudo compilar el reporte JasperReports: " + ex.getMessage(), ex);
                }
            }
            return reporteCompilado;
        }
    }

    /**
     * Genera el reporte PDF de cobros para la fecha indicada en un archivo temporal.
     */
    public Path generarPdfTemporal(LocalDate fecha) {
        Objects.requireNonNull(fecha, "La fecha del reporte es obligatoria.");
        try {
            Path destino = Files.createTempFile("cobros_del_dia_" + fecha + "_", ".pdf");
            generarPdf(fecha, destino);
            return destino;
        } catch (IOException ex) {
            throw new IllegalStateException("No se pudo crear el archivo temporal del reporte: " + ex.getMessage(), ex);
        }
    }

    /**
     * Llena el reporte con la conexión PostgreSQL administrada por Hibernate y devuelve el JasperPrint.
     */
    public JasperPrint llenarReporte(LocalDate fecha) {
        Objects.requireNonNull(fecha, "La fecha del reporte es obligatoria.");
        JasperReport jasperReport = obtenerReporteCompilado();

        final JasperPrint[] resultado = new JasperPrint[1];
        try (EntityManager em = JPAUtil.getEntityManager()) {
            Session session = em.unwrap(Session.class);
            // Reutiliza la conexión JDBC de Hibernate para no duplicar credenciales en JasperReports.
            session.doWork(connection -> {
                try (InputStream logoStream = ReporteCobrosService.class.getResourceAsStream(RUTA_LOGO)) {
                    Map<String, Object> parametros = new HashMap<>();
                    parametros.put("fecha", Date.valueOf(fecha));
                    if (logoStream != null) {
                        parametros.put("logo", logoStream);
                    }
                    resultado[0] = JasperFillManager.fillReport(jasperReport, parametros, connection);
                } catch (IOException | JRException ex) {
                    throw new IllegalStateException("No se pudo llenar el reporte de cobros: " + ex.getMessage(), ex);
                }
            });
        }
        return resultado[0];
    }

    /**
     * Exporta un JasperPrint ya generado a un archivo PDF temporal.
     */
    public Path exportarPdfTemporal(JasperPrint jasperPrint, LocalDate fecha) {
        Objects.requireNonNull(jasperPrint, "El reporte es obligatorio.");
        Objects.requireNonNull(fecha, "La fecha del reporte es obligatoria.");
        try {
            Path destino = Files.createTempFile("cobros_del_dia_" + fecha + "_", ".pdf");
            JasperExportManager.exportReportToPdfFile(jasperPrint, destino.toAbsolutePath().toString());
            return destino;
        } catch (IOException | JRException ex) {
            throw new IllegalStateException("No se pudo generar el PDF de cobros: " + ex.getMessage(), ex);
        }
    }

    /**
     * Llena el reporte con la conexión PostgreSQL administrada por Hibernate y lo exporta a PDF.
     */
    public void generarPdf(LocalDate fecha, Path destino) {
        Objects.requireNonNull(fecha, "La fecha del reporte es obligatoria.");
        Objects.requireNonNull(destino, "La ruta de destino es obligatoria.");

        JasperPrint jasperPrint = llenarReporte(fecha);
        try {
            JasperExportManager.exportReportToPdfFile(jasperPrint, destino.toAbsolutePath().toString());
        } catch (JRException ex) {
            throw new IllegalStateException("No se pudo generar el PDF de cobros: " + ex.getMessage(), ex);
        }
    }
}
