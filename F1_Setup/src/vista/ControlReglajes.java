package vista;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import javax.swing.DefaultCellEditor;
import javax.swing.DefaultComboBoxModel;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.AbstractTableModel;

import modelo.ArchivosReglaje;
import modelo.ArchivosReglaje.PerfilGuardado;
import modelo.ArchivosReglaje.ReglajeCsv;
import modelo.Tuning;
import modelo.Tuning.Area;
import modelo.Tuning.Feedback;
import modelo.Tuning.Parameter;
import modelo.Tuning.Recommendation;
import modelo.Tuning.Setup;
import modelo.Tuning.Symptom;
import modelo.Tuning.Track;

/** Conecta los componentes de puesta a punto del formulario con el modelo. */
final class ControlReglajes {
    private static final File ARCHIVO_SESION = new File("reglajes.dat");
    private static final Color COLOR_AVISO = new Color(157, 47, 37);

    private final FrmFormula1 vista;
    private final CarMap mapa;
    private final ModeloReglajes tabla;
    private final Color colorEstado;
    private final Map<Track, Perfil> perfiles = new EnumMap<>(Track.class);

    private Track circuito = Track.SPA;
    private Area area = Area.AERO;
    private boolean actualizando;

    ControlReglajes(FrmFormula1 vista) {
        this.vista = vista;
        colorEstado = vista.lblEstadoReglajes.getForeground();
        for (Track pista : Track.values()) {
            perfiles.put(pista, new Perfil(Tuning.baseline(pista)));
        }

        vista.cmbCircuito.setModel(new DefaultComboBoxModel<>(Track.values()));
        vista.cmbArea.setModel(new DefaultComboBoxModel<>(Area.values()));
        vista.cmbSintoma.setModel(new DefaultComboBoxModel<>(Symptom.values()));
        vista.cmbIntensidad.setModel(new DefaultComboBoxModel<>(new Integer[]{1, 2, 3}));
        mostrarOpciones(vista.cmbArea, Area::label, "");
        mostrarOpciones(vista.cmbSintoma, Symptom::label, "Selecciona un síntoma…");
        mostrarOpciones(vista.cmbIntensidad, nivel -> List.of("1 · Leve", "2 · Media", "3 · Alta").get(nivel - 1), "");

        mapa = new CarMap(this::cambiarArea);
        vista.pnlMapa.add(mapa, BorderLayout.CENTER);
        tabla = new ModeloReglajes();
        vista.tblReglajes.setModel(tabla);
        vista.tblReglajes.setDefaultEditor(String.class, new EditorValor());

        vista.cmbCircuito.addActionListener(evento -> cambiarCircuito());
        vista.cmbArea.addActionListener(evento -> cambiarArea((Area) vista.cmbArea.getSelectedItem()));
        vista.cmbSintoma.addActionListener(evento -> actualizarRetroalimentacion());
        vista.cmbIntensidad.addActionListener(evento -> actualizarRetroalimentacion());
        vista.txtNotas.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent evento) {
                actualizarRetroalimentacion();
            }

            @Override
            public void removeUpdate(DocumentEvent evento) {
                actualizarRetroalimentacion();
            }

            @Override
            public void changedUpdate(DocumentEvent evento) {
                actualizarRetroalimentacion();
            }
        });
        mostrarCircuito();
    }

    private static <T> void mostrarOpciones(JComboBox<T> combo, Function<T, String> nombre, String vacio) {
        DefaultListCellRenderer renderer = new DefaultListCellRenderer();
        combo.setRenderer((lista, valor, indice, seleccionado, foco) -> {
            JLabel etiqueta = (JLabel) renderer.getListCellRendererComponent(lista, valor, indice, seleccionado, foco);
            etiqueta.setText(valor == null ? vacio : nombre.apply(valor));
            return etiqueta;
        });
    }

    private Perfil perfilActual() {
        return perfiles.get(circuito);
    }

    private void cambiarCircuito() {
        Track elegido = (Track) vista.cmbCircuito.getSelectedItem();
        if (actualizando || elegido == null || elegido == circuito) {
            return;
        }
        if (!confirmarEdicion()) {
            actualizando = true;
            vista.cmbCircuito.setSelectedItem(circuito);
            actualizando = false;
            return;
        }
        circuito = elegido;
        mostrarCircuito();
    }

    private void cambiarArea(Area elegida) {
        if (actualizando || elegida == null || elegida == area) {
            return;
        }
        if (confirmarEdicion()) {
            area = elegida;
        }
        mostrarArea();
    }

    private void mostrarCircuito() {
        Perfil perfil = perfilActual();
        actualizando = true;
        vista.cmbCircuito.setSelectedItem(circuito);
        vista.lblPista.setText(String.join("  ·  ", circuito.characteristics()));
        vista.lblPista.setToolTipText(enHtml(circuito.profile() + " " + circuito.strategy()));
        vista.cmbSintoma.setSelectedItem(perfil.conSintoma ? perfil.feedback.symptom() : null);
        vista.cmbIntensidad.setSelectedItem(perfil.feedback.intensity());
        vista.txtNotas.setText(perfil.feedback.notes());
        actualizando = false;
        mostrarArea();
    }

    private void mostrarArea() {
        actualizando = true;
        vista.cmbArea.setSelectedItem(area);
        vista.cmbArea.setToolTipText(enHtml(area.description()));
        mapa.setRegion(area);
        actualizando = false;
        if (!vista.tblReglajes.isEditing()) {
            tabla.mostrarArea(area);
        }
        mostrarEstado();
    }

    private void actualizarRetroalimentacion() {
        if (actualizando) {
            return;
        }
        Perfil perfil = perfilActual();
        Symptom sintoma = (Symptom) vista.cmbSintoma.getSelectedItem();
        Integer intensidad = (Integer) vista.cmbIntensidad.getSelectedItem();
        perfil.conSintoma = sintoma != null;
        Feedback anterior = perfil.feedback;
        perfil.feedback = new Feedback(sintoma == null ? Symptom.BALANCED : sintoma,
                intensidad == null ? 2 : intensidad, vista.txtNotas.getText());
        if (perfil.propuesta != null && (anterior.symptom() != perfil.feedback.symptom()
                || anterior.intensity() != perfil.feedback.intensity() || !perfil.conSintoma)) {
            quitarPropuesta("Retroalimentación actualizada. Genera una propuesta con los datos seleccionados.");
        }
    }

    void generarPropuesta() {
        if (!confirmarEdicion()) {
            return;
        }
        Perfil perfil = perfilActual();
        if (!perfil.conSintoma) {
            vista.cmbSintoma.requestFocusInWindow();
            estado("Selecciona el síntoma observado. Usa «Sin problemas» si el monoplaza se sintió estable.", true);
            return;
        }
        Recommendation recomendacion = Tuning.recommend(circuito, perfil.actual, perfil.feedback);
        perfil.propuesta = recomendacion.setup();
        perfil.mensaje = recomendacion.explanation();
        perfil.aviso = false;
        for (Parameter parametro : Parameter.values()) {
            if (perfil.actual.value(parametro) != perfil.propuesta.value(parametro)) {
                area = parametro.area();
                break;
            }
        }
        mostrarArea();
    }

    void aplicarPropuesta() {
        if (!confirmarEdicion()) {
            return;
        }
        Perfil perfil = perfilActual();
        if (perfil.propuesta == null || perfil.propuesta.equals(perfil.actual)) {
            return;
        }
        perfil.actual = perfil.propuesta;
        quitarPropuesta("Propuesta aplicada. Copia los valores al menú de reglajes de F1 22 y vuelve a probar.");
    }

    void restablecer() {
        cancelarEdicion();
        perfilActual().actual = Tuning.baseline(circuito);
        quitarPropuesta("Reglaje base de " + circuito.shortName() + " restaurado.");
    }

    private void quitarPropuesta(String mensaje) {
        perfilActual().propuesta = null;
        estado(mensaje, false);
        tabla.actualizarValores();
    }

    private boolean confirmarEdicion() {
        return !vista.tblReglajes.isEditing() || vista.tblReglajes.getCellEditor().stopCellEditing();
    }

    private void cancelarEdicion() {
        if (vista.tblReglajes.isEditing()) {
            vista.tblReglajes.getCellEditor().cancelCellEditing();
        }
    }

    private void estado(String mensaje, boolean aviso) {
        Perfil perfil = perfilActual();
        perfil.mensaje = mensaje;
        perfil.aviso = aviso;
        mostrarEstado();
    }

    private void mostrarEstado() {
        Perfil perfil = perfilActual();
        vista.lblEstadoReglajes.setText(enHtml(perfil.mensaje));
        vista.lblEstadoReglajes.setForeground(perfil.aviso ? COLOR_AVISO : colorEstado);
        vista.btnAplicar.setEnabled(perfil.propuesta != null && !perfil.propuesta.equals(perfil.actual));
    }

    private static String enHtml(String texto) {
        return "<html>" + texto.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;") + "</html>";
    }

    void guardarSesion() {
        if (!confirmarEdicion()) {
            return;
        }
        List<PerfilGuardado> porCircuito = new ArrayList<>();
        for (Track pista : Track.values()) {
            Perfil perfil = perfiles.get(pista);
            porCircuito.add(new PerfilGuardado(pista, perfil.actual, perfil.feedback, perfil.conSintoma));
        }
        try {
            ArchivosReglaje.guardarDat(ARCHIVO_SESION, porCircuito);
            estado("Sesión guardada en reglajes.dat con los reglajes y la retroalimentación de los cinco circuitos.", false);
        } catch (IOException error) {
            estado("No se pudo guardar reglajes.dat. " + error.getMessage(), true);
        }
    }

    void cargarSesion() {
        if (!ARCHIVO_SESION.exists()) {
            estado("Aún no existe reglajes.dat. Usa «Guardar sesión (.dat)» para crearlo.", true);
            return;
        }
        try {
            List<PerfilGuardado> guardados = ArchivosReglaje.leerDat(ARCHIVO_SESION);
            cancelarEdicion();
            for (PerfilGuardado guardado : guardados) {
                Perfil perfil = new Perfil(guardado.setup());
                perfil.feedback = guardado.feedback();
                perfil.conSintoma = guardado.feedbackEntered();
                perfil.mensaje = "Reglaje y retroalimentación recuperados de reglajes.dat.";
                perfiles.put(guardado.track(), perfil);
            }
            mostrarCircuito();
        } catch (IOException | ClassNotFoundException error) {
            estado("No se pudo cargar reglajes.dat. " + error.getMessage(), true);
        }
    }

    void escribirReglaje() {
        if (!confirmarEdicion()) {
            return;
        }
        JFileChooser selector = selectorCsv("Escribir reglaje en CSV");
        selector.setSelectedFile(new File("reglaje-" + circuito.name() + ".csv"));
        if (selector.showSaveDialog(vista) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        File destino = selector.getSelectedFile();
        if (!destino.getName().toLowerCase(Locale.ROOT).endsWith(".csv")) {
            destino = new File(destino.getParentFile(), destino.getName() + ".csv");
        }
        if (destino.exists() && JOptionPane.showConfirmDialog(vista,
                "¿Reemplazar el archivo «" + destino.getName() + "»?", "Archivo existente",
                JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            ArchivosReglaje.escribirCsv(destino, circuito, perfilActual().actual);
            estado("Reglaje de " + circuito.shortName() + " escrito en «" + destino.getName() + "».", false);
        } catch (IOException error) {
            estado("No se pudo escribir el CSV. " + error.getMessage(), true);
        }
    }

    void leerReglaje() {
        if (!confirmarEdicion()) {
            return;
        }
        JFileChooser selector = selectorCsv("Leer reglaje desde CSV");
        if (selector.showOpenDialog(vista) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        try {
            ReglajeCsv guardado = ArchivosReglaje.leerCsv(selector.getSelectedFile());
            circuito = guardado.track();
            Perfil perfil = perfilActual();
            perfil.actual = guardado.setup();
            perfil.propuesta = null;
            perfil.aviso = false;
            perfil.mensaje = "Reglaje de " + circuito.shortName() + " cargado desde el CSV.";
            mostrarCircuito();
        } catch (IOException error) {
            estado("No se pudo leer el CSV. " + error.getMessage(), true);
        }
    }

    private static JFileChooser selectorCsv(String titulo) {
        JFileChooser selector = new JFileChooser();
        selector.setDialogTitle(titulo);
        selector.setAcceptAllFileFilterUsed(false);
        selector.setFileFilter(new FileNameExtensionFilter("Reglaje CSV (*.csv)", "csv"));
        return selector;
    }

    private static double leerValor(Parameter parametro, Object dato) {
        String texto = dato == null ? "" : dato.toString().strip().replace(',', '.');
        if (texto.matches("-?\\d+(\\.\\d+)?")) {
            double valor = Double.parseDouble(texto);
            if (valor >= parametro.min() && valor <= parametro.max()) {
                return parametro.normalize(valor);
            }
        }
        throw new IllegalArgumentException("Revisa «" + parametro.label() + "». El rango es de "
                + parametro.format(parametro.min()) + " a " + parametro.format(parametro.max()) + ".");
    }

    private static final class Perfil {
        private Setup actual;
        private Setup propuesta;
        private Feedback feedback = new Feedback(Symptom.BALANCED, 2, "");
        private boolean conSintoma;
        private boolean aviso;
        private String mensaje = "Edita la columna Actual o genera una propuesta después de probar el reglaje.";

        Perfil(Setup base) {
            actual = base;
        }
    }

    @SuppressWarnings("serial")
    private final class ModeloReglajes extends AbstractTableModel {
        private final String[] columnas = {"Parámetro", "Actual", "Propuesta"};
        private final List<Parameter> parametros = new ArrayList<>();

        ModeloReglajes() {
            if (vista.tblReglajes.getColumnCount() == columnas.length) {
                for (int columna = 0; columna < columnas.length; columna++) {
                    columnas[columna] = vista.tblReglajes.getColumnName(columna);
                }
            }
        }

        void mostrarArea(Area elegida) {
            parametros.clear();
            for (Parameter parametro : Parameter.values()) {
                if (parametro.area() == elegida) {
                    parametros.add(parametro);
                }
            }
            fireTableDataChanged();
        }

        void actualizarValores() {
            if (!parametros.isEmpty()) {
                fireTableRowsUpdated(0, parametros.size() - 1);
            }
        }

        @Override
        public int getRowCount() {
            return parametros.size();
        }

        @Override
        public int getColumnCount() {
            return columnas.length;
        }

        @Override
        public String getColumnName(int columna) {
            return columnas[columna];
        }

        @Override
        public Class<?> getColumnClass(int columna) {
            return String.class;
        }

        @Override
        public boolean isCellEditable(int fila, int columna) {
            return columna == 1;
        }

        @Override
        public Object getValueAt(int fila, int columna) {
            Parameter parametro = parametros.get(fila);
            Perfil perfil = perfilActual();
            return switch (columna) {
                case 0 -> parametro.label();
                case 1 -> parametro.format(perfil.actual.value(parametro));
                default -> perfil.propuesta == null ? "—" : parametro.format(perfil.propuesta.value(parametro));
            };
        }

        @Override
        public void setValueAt(Object dato, int fila, int columna) {
            if (columna != 1) {
                return;
            }
            try {
                Parameter parametro = parametros.get(fila);
                Perfil perfil = perfilActual();
                Setup actualizado = perfil.actual.with(parametro, leerValor(parametro, dato));
                if (!actualizado.equals(perfil.actual)) {
                    perfil.actual = actualizado;
                    quitarPropuesta("Reglaje actual actualizado. Haz una prueba y registra tu retroalimentación.");
                }
            } catch (IllegalArgumentException error) {
                estado(error.getMessage(), true);
            }
        }
    }

    @SuppressWarnings("serial")
    private final class EditorValor extends DefaultCellEditor {
        private final JTextField entrada;
        private Parameter parametro;
        private double valor;

        EditorValor() {
            super(new JTextField());
            entrada = (JTextField) getComponent();
            setClickCountToStart(2);
        }

        @Override
        public Component getTableCellEditorComponent(JTable componente, Object dato, boolean seleccionado,
                                                    int fila, int columna) {
            parametro = tabla.parametros.get(componente.convertRowIndexToModel(fila));
            valor = perfilActual().actual.value(parametro);
            return super.getTableCellEditorComponent(componente, Double.toString(valor), seleccionado, fila, columna);
        }

        @Override
        public Object getCellEditorValue() {
            return valor;
        }

        @Override
        public boolean stopCellEditing() {
            try {
                valor = leerValor(parametro, entrada.getText());
            } catch (IllegalArgumentException error) {
                estado(error.getMessage(), true);
                entrada.requestFocusInWindow();
                entrada.selectAll();
                return false;
            }
            return super.stopCellEditing();
        }
    }
}
