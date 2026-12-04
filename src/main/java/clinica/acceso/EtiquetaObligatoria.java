package clinica.acceso;

import javafx.scene.control.ComboBoxBase;
import javafx.scene.control.Label;
import javafx.scene.control.TextInputControl;

/**
 * Quita el asterisco de un Label obligatorio cuando su campo asociado tiene valor
 * y lo vuelve a mostrar si el campo queda vacío.
 */
public final class EtiquetaObligatoria {

    private EtiquetaObligatoria() {
    }

    public static void vincular(Label etiqueta, String textoBase, TextInputControl campo) {
        if (etiqueta == null || campo == null) {
            return;
        }
        actualizar(etiqueta, textoBase, campo.getText() != null && !campo.getText().isBlank());
        campo.textProperty().addListener((obs, ant, nuevo) ->
                actualizar(etiqueta, textoBase, nuevo != null && !nuevo.isBlank()));
    }

    public static void vincular(Label etiqueta, String textoBase, ComboBoxBase<?> control) {
        if (etiqueta == null || control == null) {
            return;
        }
        actualizar(etiqueta, textoBase, control.getValue() != null);
        control.valueProperty().addListener((obs, ant, nuevo) ->
                actualizar(etiqueta, textoBase, nuevo != null));
    }

    private static void actualizar(Label etiqueta, String textoBase, boolean lleno) {
        etiqueta.setText(lleno ? textoBase : textoBase + " *");
    }
}
