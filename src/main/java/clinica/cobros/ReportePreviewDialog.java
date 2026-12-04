package clinica.cobros;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;
import net.sf.jasperreports.engine.JRException;
import net.sf.jasperreports.engine.JasperPrint;
import net.sf.jasperreports.engine.JasperPrintManager;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Objects;

/**
 * Muestra una vista previa en JavaFX de las páginas de un JasperPrint antes de exportar a PDF.
 */
public final class ReportePreviewDialog {

    private static final float ZOOM_PREVIEW = 1.4f;

    private ReportePreviewDialog() {
    }

    /**
     * Abre una ventana modal con la vista previa del reporte y ejecuta {@code onConfirmarExportacion}
     * si el usuario decide generar y abrir el PDF.
     */
    public static void mostrar(Window owner,
                               String titulo,
                               JasperPrint jasperPrint,
                               Runnable onConfirmarExportacion) {
        Objects.requireNonNull(jasperPrint, "El reporte es obligatorio.");

        int totalPaginas = Math.max(1, jasperPrint.getPages().size());
        final int[] paginaActual = {0};

        ImageView imageView = new ImageView();
        imageView.setPreserveRatio(true);
        imageView.setSmooth(true);

        StackPane contenedorPagina = new StackPane(imageView);
        contenedorPagina.setPadding(new Insets(16));

        ScrollPane scrollPane = new ScrollPane(contenedorPagina);
        scrollPane.setFitToWidth(true);

        Label lblPagina = new Label();
        Button btnAnterior = new Button("Anterior");
        Button btnSiguiente = new Button("Siguiente");
        Button btnExportar = new Button("Generar y abrir PDF");
        Button btnCerrar = new Button("Cerrar");
        btnExportar.getStyleClass().add("primary-button");

        Runnable actualizarPagina = () -> {
            int idx = paginaActual[0];
            lblPagina.setText("Página " + (idx + 1) + " de " + totalPaginas);
            btnAnterior.setDisable(idx <= 0);
            btnSiguiente.setDisable(idx >= totalPaginas - 1);
            if (!jasperPrint.getPages().isEmpty()) {
                imageView.setImage(renderizarPagina(jasperPrint, idx));
            }
        };

        btnAnterior.setOnAction(e -> {
            if (paginaActual[0] > 0) {
                paginaActual[0]--;
                actualizarPagina.run();
            }
        });
        btnSiguiente.setOnAction(e -> {
            if (paginaActual[0] < totalPaginas - 1) {
                paginaActual[0]++;
                actualizarPagina.run();
            }
        });

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox barraInferior = new HBox(10, btnAnterior, lblPagina, btnSiguiente, spacer, btnCerrar, btnExportar);
        barraInferior.setAlignment(Pos.CENTER_LEFT);
        barraInferior.setPadding(new Insets(10, 14, 10, 14));

        BorderPane root = new BorderPane();
        root.setCenter(scrollPane);
        root.setBottom(barraInferior);
        root.getStyleClass().add("content-area");

        Scene scene = new Scene(root, 860, 720);
        String css = ReportePreviewDialog.class.getResource("/clinica/acceso/clinica.css").toExternalForm();
        scene.getStylesheets().add(css);
        if (owner != null && owner.getScene() != null
                && owner.getScene().getRoot().getStyleClass().contains("dark-theme")) {
            root.getStyleClass().add("dark-theme");
        }

        Stage dialog = new Stage();
        dialog.setTitle(titulo);
        dialog.initModality(Modality.WINDOW_MODAL);
        if (owner != null) {
            dialog.initOwner(owner);
        }
        dialog.setScene(scene);

        btnCerrar.setOnAction(e -> dialog.close());
        btnExportar.setOnAction(e -> {
            dialog.close();
            if (onConfirmarExportacion != null) {
                onConfirmarExportacion.run();
            }
        });

        actualizarPagina.run();
        dialog.showAndWait();
    }

    private static Image renderizarPagina(JasperPrint jasperPrint, int pageIndex) {
        try {
            java.awt.Image awtImage = JasperPrintManager.printPageToImage(jasperPrint, pageIndex, ZOOM_PREVIEW);
            BufferedImage buffered = (BufferedImage) awtImage;
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            ImageIO.write(buffered, "png", baos);
            return new Image(new ByteArrayInputStream(baos.toByteArray()));
        } catch (JRException | IOException ex) {
            throw new IllegalStateException("No se pudo renderizar la vista previa del reporte: " + ex.getMessage(), ex);
        }
    }
}
