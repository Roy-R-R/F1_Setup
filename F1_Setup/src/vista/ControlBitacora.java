package vista;

import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Locale;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableModel;
import modelo.ArchivosPruebas;
import modelo.BitacoraPruebas;
import modelo.PruebaAerodinamica;
import modelo.PruebaFrenos;
import modelo.PruebaLlantas;
import modelo.PruebaReglaje;
import modelo.Tuning.Track;

/** Conecta el formulario de NetBeans con los registros de pruebas en pista. */
final class ControlBitacora {
    private static final File ARCHIVO_DAT = new File("pruebas.dat");
    private static final String[] COLUMNAS = {
        "Tipo", "Nombre", "Circuito", "Referencia (s)", "Prueba (s)", "Resumen"
    };

    private final FrmFormula1 vista;
    private final BitacoraPruebas bitacora = new BitacoraPruebas();
    private final DefaultTableModel tabla = new DefaultTableModel(COLUMNAS, 0) {
        private static final long serialVersionUID = 1L;

        @Override
        public boolean isCellEditable(int fila, int columna) {
            return false;
        }
    };
    private boolean cambiosSinGuardar;
    private boolean archivoConocido;

    ControlBitacora(FrmFormula1 vista) {
        this.vista = vista;
        vista.cmbCircuitoPrueba.setModel(new DefaultComboBoxModel<>(Track.values()));
        vista.tblPruebas.setModel(tabla);
        vista.tblPruebas.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        vista.tblPruebas.setFillsViewportHeight(true);
        vista.tblPruebas.getAccessibleContext().setAccessibleName("Pruebas registradas");
        vista.barraComparables.getAccessibleContext().setAccessibleName("Proporción de pruebas comparables");

        vista.radAero.addActionListener(evento -> actualizarCampos());
        vista.radLlantas.addActionListener(evento -> actualizarCampos());
        vista.radFrenos.addActionListener(evento -> actualizarCampos());
        vista.chkComparables.setToolTipText("Marca esta opción si las dos vueltas se hicieron en condiciones comparables.");
        vista.chkComparables.addActionListener(evento -> {
            if (vista.chkComparables.isSelected()) {
                mostrarEstado("La mejora se calculará al guardar la prueba.");
            } else {
                mostrarEstado("La prueba se registrará sin comparar sus tiempos.");
            }
        });
        vista.tblPruebas.getSelectionModel().addListSelectionListener(evento -> {
            if (!evento.getValueIsAdjusting()) {
                mostrarSeleccion();
            }
        });

        reiniciarCampos();
        actualizarTabla(-1);
        mostrarEstado("Registra una prueba para comenzar.");
    }

    private void actualizarCampos() {
        vista.txtVelocidad.setEnabled(vista.radAero.isSelected());
        vista.txtTemperatura.setEnabled(vista.radLlantas.isSelected());
        vista.txtDistancia.setEnabled(vista.radFrenos.isSelected());
    }

    private PruebaReglaje leerFormulario() {
        String nombre = vista.txtNombre.getText().strip();
        if (nombre.isEmpty()) {
            vista.txtNombre.requestFocusInWindow();
            throw new IllegalArgumentException("Escribe un nombre para la prueba.");
        }
        Track circuito = (Track) vista.cmbCircuitoPrueba.getSelectedItem();
        double referencia = leerNumero(vista.txtReferencia, "Tiempo de referencia");
        double tiempo = leerNumero(vista.txtTiempo, "Tiempo de prueba");
        boolean comparable = vista.chkComparables.isSelected();

        if (vista.radAero.isSelected()) {
            double velocidad = leerNumero(vista.txtVelocidad, "Velocidad punta");
            return new PruebaAerodinamica(nombre, circuito, referencia, tiempo, comparable, velocidad);
        }
        if (vista.radLlantas.isSelected()) {
            double temperatura = leerNumero(vista.txtTemperatura, "Temperatura media");
            return new PruebaLlantas(nombre, circuito, referencia, tiempo, comparable, temperatura);
        }
        double distancia = leerNumero(vista.txtDistancia, "Distancia de frenado");
        return new PruebaFrenos(nombre, circuito, referencia, tiempo, comparable, distancia);
    }

    private double leerNumero(JTextField campo, String etiqueta) {
        try {
            double valor = Double.parseDouble(campo.getText().strip().replace(',', '.'));
            if (Double.isFinite(valor) && valor > 0) {
                return valor;
            }
        } catch (NumberFormatException error) {
            // La validación de abajo también cubre texto vacío o incompleto.
        }
        campo.requestFocusInWindow();
        throw new IllegalArgumentException("Ingresa un número mayor que cero en «" + etiqueta + "».");
    }

    void registrarPrueba() {
        try {
            bitacora.registrar(leerFormulario());
            cambiosSinGuardar = true;
            actualizarTabla(bitacora.registros().size() - 1);
            mostrarEstado("Prueba registrada.");
        } catch (IllegalArgumentException error) {
            mostrarEstado(error.getMessage());
        }
    }

    void modificarSeleccionado() {
        int fila = filaSeleccionada();
        if (fila < 0) {
            mostrarEstado("Selecciona la prueba que deseas modificar.");
            return;
        }
        try {
            bitacora.modificar(fila, leerFormulario());
            cambiosSinGuardar = true;
            actualizarTabla(fila);
            mostrarEstado("Prueba modificada.");
        } catch (IllegalArgumentException error) {
            mostrarEstado(error.getMessage());
        }
    }

    void eliminarSeleccionado() {
        int fila = filaSeleccionada();
        if (fila < 0) {
            mostrarEstado("Selecciona la prueba que deseas eliminar.");
            return;
        }
        PruebaReglaje prueba = bitacora.registros().get(fila);
        if (confirmar("¿Eliminar la prueba «" + prueba.nombre() + "»?", "Eliminar prueba")) {
            bitacora.eliminar(fila);
            cambiosSinGuardar = true;
            reiniciarCampos();
            actualizarTabla(-1);
            mostrarEstado("Prueba eliminada.");
        }
    }

    void limpiarFormulario() {
        reiniciarCampos();
        mostrarEstado("Formulario listo para una nueva prueba.");
        vista.txtNombre.requestFocusInWindow();
    }

    private void reiniciarCampos() {
        vista.tblPruebas.clearSelection();
        vista.txtNombre.setText("");
        vista.cmbCircuitoPrueba.setSelectedItem(Track.SPA);
        vista.txtReferencia.setText("");
        vista.txtTiempo.setText("");
        limpiarMetricas();
        vista.radAero.setSelected(true);
        vista.chkComparables.setSelected(true);
        actualizarCampos();
        mostrarSeleccion();
    }

    private void limpiarMetricas() {
        vista.txtVelocidad.setText("");
        vista.txtTemperatura.setText("");
        vista.txtDistancia.setText("");
    }

    private int filaSeleccionada() {
        int fila = vista.tblPruebas.getSelectedRow();
        return fila < 0 ? -1 : vista.tblPruebas.convertRowIndexToModel(fila);
    }

    private void mostrarSeleccion() {
        int fila = filaSeleccionada();
        vista.btnRegistrar.setEnabled(fila < 0);
        vista.btnModificar.setEnabled(fila >= 0);
        vista.btnEliminar.setEnabled(fila >= 0);
        if (fila < 0) {
            mostrarResumen("Selecciona una fila para ver el resumen o editarla.");
            return;
        }

        PruebaReglaje prueba = bitacora.registros().get(fila);
        vista.txtNombre.setText(prueba.nombre());
        vista.cmbCircuitoPrueba.setSelectedItem(prueba.circuito());
        vista.txtReferencia.setText(Double.toString(prueba.tiempoReferencia()));
        vista.txtTiempo.setText(Double.toString(prueba.tiempoPrueba()));
        vista.chkComparables.setSelected(prueba.comparable());
        limpiarMetricas();
        String valor = Double.toString(prueba.valorMetrica());
        if (prueba instanceof PruebaAerodinamica) {
            vista.radAero.setSelected(true);
            vista.txtVelocidad.setText(valor);
        } else if (prueba instanceof PruebaLlantas) {
            vista.radLlantas.setSelected(true);
            vista.txtTemperatura.setText(valor);
        } else {
            vista.radFrenos.setSelected(true);
            vista.txtDistancia.setText(valor);
        }
        actualizarCampos();
        mostrarResumen(prueba.generarResumen());
    }

    private void actualizarTabla(int fila) {
        vista.tblPruebas.clearSelection();
        vista.tblPruebas.getSelectionModel().setAnchorSelectionIndex(-1);
        vista.tblPruebas.getSelectionModel().setLeadSelectionIndex(-1);
        tabla.setRowCount(0);
        List<PruebaReglaje> registros = bitacora.registros();
        for (PruebaReglaje prueba : registros) {
            tabla.addRow(new Object[] {
                prueba.tipo(), prueba.nombre(), prueba.circuito().label(), formato(prueba.tiempoReferencia()),
                formato(prueba.tiempoPrueba()), prueba.generarResumen()
            });
        }
        int comparables = bitacora.comparables();
        String promedio = comparables == 0 ? "—" : formato(bitacora.promedioMejora()) + " s";
        vista.lblTotales.setText("Pruebas registradas: " + registros.size() + "  |  Mejora media: " + promedio);
        vista.barraComparables.setMaximum(Math.max(1, registros.size()));
        vista.barraComparables.setValue(comparables);
        vista.barraComparables.setStringPainted(true);
        vista.barraComparables.setString(comparables + " de " + registros.size() + " comparables");

        if (fila >= 0) {
            int filaVista = vista.tblPruebas.convertRowIndexToView(fila);
            vista.tblPruebas.setRowSelectionInterval(filaVista, filaVista);
            vista.tblPruebas.scrollRectToVisible(vista.tblPruebas.getCellRect(filaVista, 0, true));
        } else {
            mostrarSeleccion();
        }
    }

    void guardarBitacora() {
        if (ARCHIVO_DAT.exists() && !archivoConocido
                && !confirmar("Ya existe pruebas.dat. ¿Reemplazarlo?", "Archivo existente")) {
            return;
        }
        try {
            ArchivosPruebas.guardarDat(ARCHIVO_DAT, bitacora.registros());
            archivoConocido = true;
            cambiosSinGuardar = false;
            mostrarEstado("Bitácora guardada en pruebas.dat.");
        } catch (IOException error) {
            mostrarEstado("No se pudo guardar pruebas.dat. " + error.getMessage());
        }
    }

    void cargarBitacora() {
        if (!ARCHIVO_DAT.exists()) {
            mostrarEstado("Todavía no existe pruebas.dat. Guarda la bitácora para crearlo.");
            return;
        }
        if (cambiosSinGuardar && !confirmar("¿Descartar los cambios sin guardar?", "Cargar bitácora")) {
            return;
        }
        try {
            bitacora.reemplazar(ArchivosPruebas.leerDat(ARCHIVO_DAT));
            archivoConocido = true;
            cambiosSinGuardar = false;
            reiniciarCampos();
            actualizarTabla(-1);
            mostrarEstado("Bitácora cargada desde pruebas.dat.");
        } catch (IOException | ClassNotFoundException error) {
            mostrarEstado("No se pudo cargar pruebas.dat. " + error.getMessage());
        }
    }

    void exportarBitacora() {
        JFileChooser selector = new JFileChooser();
        selector.setDialogTitle("Exportar bitácora a CSV");
        selector.setFileFilter(new FileNameExtensionFilter("Archivos CSV", "csv"));
        selector.setSelectedFile(new File("bitacora-pruebas.csv"));
        if (selector.showSaveDialog(vista) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        File destino = selector.getSelectedFile();
        if (!destino.getName().toLowerCase(Locale.ROOT).endsWith(".csv")) {
            destino = new File(destino.getParentFile(), destino.getName() + ".csv");
        }
        if (destino.exists() && !confirmar("¿Reemplazar «" + destino.getName() + "»?", "Archivo existente")) {
            return;
        }
        try {
            ArchivosPruebas.escribirCsv(destino, bitacora.registros());
            mostrarEstado("Bitácora exportada a «" + destino.getName() + "».");
        } catch (IOException error) {
            mostrarEstado("No se pudo exportar el CSV. " + error.getMessage());
        }
    }

    private boolean confirmar(String mensaje, String titulo) {
        return JOptionPane.showConfirmDialog(vista, mensaje, titulo, JOptionPane.YES_NO_OPTION)
                == JOptionPane.YES_OPTION;
    }

    private void mostrarEstado(String mensaje) {
        vista.lblEstadoBitacora.setText(mensaje);
        vista.lblEstadoBitacora.setToolTipText(mensaje);
    }

    private void mostrarResumen(String mensaje) {
        vista.lblResumen.setText(mensaje);
        vista.lblResumen.setToolTipText(mensaje);
    }

    private String formato(double segundos) {
        return String.format(Locale.ROOT, "%.3f", segundos);
    }
}
