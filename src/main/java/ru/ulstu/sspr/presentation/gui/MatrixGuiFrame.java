package ru.ulstu.sspr.presentation.gui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Rectangle;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.Closeable;
import java.io.IOException;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.CancellationException;
import java.util.concurrent.atomic.AtomicInteger;
import javax.swing.BorderFactory;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableColumn;

import ru.ulstu.sspr.application.dto.GenerateMatrixResponse;
import ru.ulstu.sspr.application.dto.MatrixStorageMode;
import ru.ulstu.sspr.application.dto.SortMatrixResponse;
import ru.ulstu.sspr.application.interactor.CreateLargeMatrixInteractor;
import ru.ulstu.sspr.application.interactor.SortMatrixRowsInteractor;
import ru.ulstu.sspr.domain.model.Matrix;
import ru.ulstu.sspr.domain.model.MatrixGenerationSpec;
import ru.ulstu.sspr.presentation.common.MatrixTextFormatter;

/**
 * Multithreaded Swing GUI frame for Lab 2.1: generates and displays large numeric
 * matrices (1000x1000 to 20000x20000 and higher) on a single dedicated background
 * thread while keeping the UI responsive, and executes Variant 20 row sorting.
 */
public final class MatrixGuiFrame extends JFrame {
    private static final long serialVersionUID = 1L;

    private static final int WINDOW_WIDTH = 1_120;
    private static final int WINDOW_HEIGHT = 720;
    private static final int MINIMUM_WIDTH = 860;
    private static final int MINIMUM_HEIGHT = 540;
    private static final int PANEL_GAP = 8;
    private static final int TABLE_ROW_HEIGHT = 22;
    private static final int ROW_HEADER_COLUMN_WIDTH = 84;
    private static final int DATA_COLUMN_WIDTH = 88;
    private static final int PROGRESS_BAR_WIDTH = 240;
    private static final int PROGRESS_BAR_HEIGHT = 22;
    private static final int PROGRESS_UPDATES_TARGET = 200;
    private static final int PROGRESS_MAX_PERCENT = 100;
    private static final long PERCENT_SCALE = 100L;
    private static final int TABLE_FONT_SIZE = 12;

    private static final Color ROW_HEADER_BACKGROUND = new Color(242, 244, 247);

    private static final String WINDOW_TITLE = "Генератор матриц";
    private static final String MENU_FILE = "Файл";
    private static final String MENU_EXIT = "Выход";
    private static final String MENU_HELP = "Справка";
    private static final String MENU_ABOUT = "О программе";
    private static final String PROGRESS_EMPTY = "";
    private static final String PROGRESS_ZERO = "0%";
    private static final String PROGRESS_FULL = "100%";
    private static final String PERCENT_SUFFIX = "%";

    private static final String STATUS_READY = "Готово к генерации матрицы.";
    private static final String STATUS_GENERATING_FORMAT =
            "Генерация матрицы %d×%d в отдельном потоке...";
    private static final String STATUS_PROGRESS_FORMAT =
            "Генерация: %d / %d строк (%d%%)";
    private static final String STATUS_GENERATED_FORMAT =
            "Сгенерирована матрица %d×%d (%s, %s) за %s";
    private static final String STATUS_CANCELLED = "Генерация отменена пользователем.";
    private static final String STATUS_SORTING =
            "Выполняется сортировка строк по возрастанию первых элементов...";
    private static final String STATUS_SORTED_FORMAT =
            "Строки упорядочены по возрастанию первых элементов (%d×%d) за %s";
    private static final String STATUS_JUMPED_FORMAT = "Переход к ячейке [%d, %d]";

    private static final String TYPE_FRACTIONAL = "дробные";
    private static final String TYPE_INTEGER = "целые";
    private static final String STORAGE_IN_MEMORY = "ОЗУ";
    private static final String STORAGE_DISK_PAGED = "дисковый кэш";

    private static final String DIALOG_ERROR_TITLE = "Ошибка";
    private static final String ERR_NULL_CREATE_INTERACTOR = "createMatrixInteractor must not be null";
    private static final String ERR_NULL_SORT_INTERACTOR = "sortMatrixInteractor must not be null";
    private static final String ERR_GENERATION_FAILED_FORMAT = "Ошибка генерации матрицы: %s";
    private static final String ERR_SORT_FAILED_FORMAT = "Ошибка сортировки матрицы: %s";

    private static final String GENERATOR_THREAD_NAME = "matrix-generator-worker";
    private static final String SORTER_THREAD_NAME = "matrix-sorter-worker";

    private final transient CreateLargeMatrixInteractor createMatrixInteractor;
    private final transient SortMatrixRowsInteractor sortMatrixInteractor;

    private final MatrixParametersPanel parametersPanel = new MatrixParametersPanel();
    private final MatrixTableModel tableModel = new MatrixTableModel();
    private final MatrixNavigationBar navigationBar = new MatrixNavigationBar(tableModel.maxVisibleColumns());
    private final JTable matrixTable = new JTable(tableModel);
    private final JProgressBar progressBar = new JProgressBar(0, PROGRESS_MAX_PERCENT);
    private final JLabel statusLabel = new JLabel(STATUS_READY);
    private final JPanel extensionPanel = new JPanel(new BorderLayout(PANEL_GAP, PANEL_GAP));

    private transient Matrix ownedBaseMatrix;
    private transient Matrix displayedMatrix;
    private transient Thread activeWorkerThread;

    public MatrixGuiFrame(
            CreateLargeMatrixInteractor createMatrixInteractor,
            SortMatrixRowsInteractor sortMatrixInteractor
    ) {
        super(WINDOW_TITLE);
        this.createMatrixInteractor = Objects.requireNonNull(
                createMatrixInteractor,
                ERR_NULL_CREATE_INTERACTOR
        );
        this.sortMatrixInteractor = Objects.requireNonNull(
                sortMatrixInteractor,
                ERR_NULL_SORT_INTERACTOR
        );

        configureWindow();
        setJMenuBar(buildMenuBar());
        configureTableAndStatus();
        buildLayout();
        bindEvents();
        navigationBar.updateState(displayedMatrix, tableModel);
    }

    private static void closeMatrixQuietly(Matrix matrix) {
        if (matrix instanceof Closeable closeable) {
            try {
                closeable.close();
            } catch (IOException ignored) {
                // Best-effort cleanup of backing temporary file.
            }
        }
    }

    private static String extractErrorMessage(RuntimeException error) {
        return error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage();
    }

    public JPanel extensionPanel() {
        return extensionPanel;
    }

    public Matrix displayedMatrix() {
        return displayedMatrix;
    }

    public void setStatusMessage(String message) {
        statusLabel.setText(message);
    }

    private void configureWindow() {
        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        setSize(WINDOW_WIDTH, WINDOW_HEIGHT);
        setMinimumSize(new Dimension(MINIMUM_WIDTH, MINIMUM_HEIGHT));
        setLocationRelativeTo(null);
    }

    private JMenuBar buildMenuBar() {
        JMenuBar menuBar = new JMenuBar();

        JMenu fileMenu = new JMenu(MENU_FILE);
        JMenuItem exitItem = new JMenuItem(MENU_EXIT);
        exitItem.addActionListener(event -> dispatchEvent(new WindowEvent(this, WindowEvent.WINDOW_CLOSING)));
        fileMenu.add(exitItem);

        JMenu helpMenu = new JMenu(MENU_HELP);
        JMenuItem aboutItem = new JMenuItem(MENU_ABOUT);
        aboutItem.addActionListener(event -> AboutDialog.show(this));
        helpMenu.add(aboutItem);

        menuBar.add(fileMenu);
        menuBar.add(helpMenu);
        return menuBar;
    }

    private void configureTableAndStatus() {
        progressBar.setStringPainted(true);
        progressBar.setString(PROGRESS_EMPTY);
        progressBar.setPreferredSize(new Dimension(PROGRESS_BAR_WIDTH, PROGRESS_BAR_HEIGHT));

        matrixTable.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        matrixTable.setRowHeight(TABLE_ROW_HEIGHT);
        matrixTable.setFont(new Font(Font.MONOSPACED, Font.PLAIN, TABLE_FONT_SIZE));
        matrixTable.getTableHeader().setReorderingAllowed(false);
        matrixTable.setFillsViewportHeight(true);

        DefaultTableCellRenderer numericRenderer = new DefaultTableCellRenderer();
        numericRenderer.setHorizontalAlignment(SwingConstants.RIGHT);
        matrixTable.setDefaultRenderer(Object.class, new MatrixCellRenderer(numericRenderer));
    }

    private void buildLayout() {
        JPanel root = new JPanel(new BorderLayout(PANEL_GAP, PANEL_GAP));
        root.setBorder(BorderFactory.createEmptyBorder(PANEL_GAP, PANEL_GAP, PANEL_GAP, PANEL_GAP));

        JPanel topStack = new JPanel(new BorderLayout(PANEL_GAP, PANEL_GAP));
        topStack.add(parametersPanel, BorderLayout.NORTH);
        topStack.add(navigationBar, BorderLayout.SOUTH);

        JPanel centerStack = new JPanel(new BorderLayout(PANEL_GAP, PANEL_GAP));
        centerStack.add(new JScrollPane(matrixTable), BorderLayout.CENTER);
        centerStack.add(extensionPanel, BorderLayout.SOUTH);

        JPanel statusPanel = new JPanel(new BorderLayout(PANEL_GAP, 0));
        statusPanel.add(statusLabel, BorderLayout.CENTER);
        statusPanel.add(progressBar, BorderLayout.EAST);

        root.add(topStack, BorderLayout.NORTH);
        root.add(centerStack, BorderLayout.CENTER);
        root.add(statusPanel, BorderLayout.SOUTH);

        setContentPane(root);
    }

    private void bindEvents() {
        parametersPanel.onGenerate(this::startMatrixGeneration);
        parametersPanel.onCancel(this::cancelActiveWorker);
        parametersPanel.onSort(this::startMatrixSorting);

        navigationBar.onFirstColumns(() -> navigateColumns(0));
        navigationBar.onPreviousColumns(() -> navigateColumns(
                tableModel.columnOffset() - tableModel.maxVisibleColumns()
        ));
        navigationBar.onNextColumns(() -> navigateColumns(
                tableModel.columnOffset() + tableModel.maxVisibleColumns()
        ));
        navigationBar.onLastColumns(() -> navigateColumns(tableModel.maxColumnOffset()));
        navigationBar.onJump(this::jumpToCell);

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent event) {
                cancelActiveWorker();
                closeMatrixQuietly(ownedBaseMatrix);
                ownedBaseMatrix = null;
                displayedMatrix = null;
            }
        });
    }

    private void startMatrixGeneration() {
        MatrixGenerationSpec spec;
        try {
            spec = parametersPanel.parseGenerationSpec();
        } catch (IllegalArgumentException e) {
            showError(e.getMessage());
            return;
        }

        parametersPanel.setGenerationBusy(true, displayedMatrix != null);
        progressBar.setIndeterminate(false);
        progressBar.setValue(0);
        progressBar.setString(PROGRESS_ZERO);
        statusLabel.setText(String.format(Locale.ROOT, STATUS_GENERATING_FORMAT, spec.rows(), spec.cols()));

        int reportStep = Math.max(1, spec.rows() / PROGRESS_UPDATES_TARGET);
        AtomicInteger lastReportedRow = new AtomicInteger(0);

        Thread worker = new Thread(
                () -> runGenerationWorker(spec, reportStep, lastReportedRow),
                GENERATOR_THREAD_NAME
        );
        worker.setDaemon(true);
        activeWorkerThread = worker;
        worker.start();
    }

    private void runGenerationWorker(
            MatrixGenerationSpec spec,
            int reportStep,
            AtomicInteger lastReportedRow
    ) {
        try {
            GenerateMatrixResponse response = createMatrixInteractor.execute(
                    spec,
                    (completed, total) -> reportProgressIfDue(completed, total, reportStep, lastReportedRow)
            );
            SwingUtilities.invokeLater(() -> onGenerationSucceeded(response));
        } catch (CancellationException e) {
            SwingUtilities.invokeLater(this::onGenerationCancelled);
        } catch (RuntimeException e) {
            SwingUtilities.invokeLater(() -> onGenerationFailed(e));
        }
    }

    private void reportProgressIfDue(
            int completed,
            int total,
            int reportStep,
            AtomicInteger lastReportedRow
    ) {
        int previous = lastReportedRow.get();
        boolean due = completed == total || completed - previous >= reportStep;
        if (due && lastReportedRow.compareAndSet(previous, completed)) {
            int percent = (int) ((completed * PERCENT_SCALE) / total);
            SwingUtilities.invokeLater(() -> updateGenerationProgress(completed, total, percent));
        }
    }

    private void updateGenerationProgress(int completedRows, int totalRows, int percent) {
        progressBar.setValue(percent);
        progressBar.setString(percent + PERCENT_SUFFIX);
        statusLabel.setText(String.format(Locale.ROOT, STATUS_PROGRESS_FORMAT, completedRows, totalRows, percent));
    }

    private void onGenerationSucceeded(GenerateMatrixResponse response) {
        activeWorkerThread = null;
        Matrix previousBase = ownedBaseMatrix;
        Matrix generated = response.matrix();

        ownedBaseMatrix = generated;
        displayedMatrix = generated;
        tableModel.setMatrix(generated);
        applyTableColumnWidths();
        closeMatrixQuietly(previousBase);

        parametersPanel.setGenerationBusy(false, true);
        progressBar.setValue(PROGRESS_MAX_PERCENT);
        progressBar.setString(PROGRESS_FULL);
        navigationBar.updateState(displayedMatrix, tableModel);

        String numberType = generated.isFractional() ? TYPE_FRACTIONAL : TYPE_INTEGER;
        String storageLabel = response.storageMode() == MatrixStorageMode.DISK_PAGED
                ? STORAGE_DISK_PAGED
                : STORAGE_IN_MEMORY;
        statusLabel.setText(String.format(
                Locale.ROOT,
                STATUS_GENERATED_FORMAT,
                generated.rows(),
                generated.cols(),
                numberType,
                storageLabel,
                MatrixTextFormatter.formatDuration(response.elapsedNanos())
        ));
    }

    private void onGenerationCancelled() {
        activeWorkerThread = null;
        parametersPanel.setGenerationBusy(false, displayedMatrix != null);
        progressBar.setValue(0);
        progressBar.setString(PROGRESS_EMPTY);
        statusLabel.setText(STATUS_CANCELLED);
    }

    private void onGenerationFailed(RuntimeException error) {
        activeWorkerThread = null;
        parametersPanel.setGenerationBusy(false, displayedMatrix != null);
        progressBar.setValue(0);
        progressBar.setString(PROGRESS_EMPTY);
        showError(String.format(Locale.ROOT, ERR_GENERATION_FAILED_FORMAT, extractErrorMessage(error)));
    }

    private void startMatrixSorting() {
        Matrix current = displayedMatrix;
        if (current == null) {
            return;
        }

        parametersPanel.setSortingBusy(true, true);
        progressBar.setIndeterminate(true);
        progressBar.setString(PROGRESS_EMPTY);
        statusLabel.setText(STATUS_SORTING);

        Thread sorter = new Thread(() -> runSortWorker(current), SORTER_THREAD_NAME);
        sorter.setDaemon(true);
        activeWorkerThread = sorter;
        sorter.start();
    }

    private void runSortWorker(Matrix matrixToSort) {
        try {
            SortMatrixResponse response = sortMatrixInteractor.execute(matrixToSort);
            SwingUtilities.invokeLater(() -> onSortSucceeded(response));
        } catch (RuntimeException e) {
            SwingUtilities.invokeLater(() -> onSortFailed(e));
        }
    }

    private void onSortSucceeded(SortMatrixResponse response) {
        activeWorkerThread = null;
        Matrix sorted = response.sortedMatrix();
        int preservedOffset = tableModel.columnOffset();

        displayedMatrix = sorted;
        tableModel.setMatrix(sorted);
        tableModel.setColumnOffset(preservedOffset);
        applyTableColumnWidths();

        parametersPanel.setSortingBusy(false, true);
        progressBar.setIndeterminate(false);
        progressBar.setValue(PROGRESS_MAX_PERCENT);
        progressBar.setString(PROGRESS_FULL);
        navigationBar.updateState(displayedMatrix, tableModel);

        statusLabel.setText(String.format(
                Locale.ROOT,
                STATUS_SORTED_FORMAT,
                sorted.rows(),
                sorted.cols(),
                MatrixTextFormatter.formatDuration(response.elapsedNanos())
        ));
    }

    private void onSortFailed(RuntimeException error) {
        activeWorkerThread = null;
        parametersPanel.setSortingBusy(false, displayedMatrix != null);
        progressBar.setIndeterminate(false);
        progressBar.setValue(0);
        progressBar.setString(PROGRESS_EMPTY);
        showError(String.format(Locale.ROOT, ERR_SORT_FAILED_FORMAT, extractErrorMessage(error)));
    }

    private void cancelActiveWorker() {
        Thread worker = activeWorkerThread;
        if (worker != null) {
            worker.interrupt();
        }
    }

    private void navigateColumns(int targetOffset) {
        tableModel.setColumnOffset(targetOffset);
        applyTableColumnWidths();
        navigationBar.updateState(displayedMatrix, tableModel);
    }

    private void jumpToCell() {
        Matrix current = displayedMatrix;
        if (current == null) {
            return;
        }

        MatrixNavigationBar.CellTarget target;
        try {
            target = navigationBar.parseJumpTarget(current);
        } catch (IllegalArgumentException e) {
            showError(e.getMessage());
            return;
        }

        int zeroRow = target.rowOneBased() - 1;
        int zeroCol = target.colOneBased() - 1;
        tableModel.setColumnOffset(Math.min(zeroCol, tableModel.maxColumnOffset()));
        applyTableColumnWidths();
        navigationBar.updateState(displayedMatrix, tableModel);

        int tableCol = tableModel.toTableColumnIndex(zeroCol);
        matrixTable.changeSelection(zeroRow, tableCol, false, false);
        Rectangle cellRect = matrixTable.getCellRect(zeroRow, tableCol, true);
        matrixTable.scrollRectToVisible(cellRect);
        statusLabel.setText(String.format(
                Locale.ROOT,
                STATUS_JUMPED_FORMAT,
                target.rowOneBased(),
                target.colOneBased()
        ));
    }

    private void applyTableColumnWidths() {
        int columnCount = matrixTable.getColumnModel().getColumnCount();
        if (columnCount == 0) {
            return;
        }

        TableColumn rowHeaderCol = matrixTable.getColumnModel().getColumn(0);
        rowHeaderCol.setPreferredWidth(ROW_HEADER_COLUMN_WIDTH);
        for (int i = 1; i < columnCount; i++) {
            matrixTable.getColumnModel().getColumn(i).setPreferredWidth(DATA_COLUMN_WIDTH);
        }
    }

    private void showError(String message) {
        JOptionPane.showMessageDialog(this, message, DIALOG_ERROR_TITLE, JOptionPane.ERROR_MESSAGE);
    }

    private static final class MatrixCellRenderer extends DefaultTableCellRenderer {
        private static final long serialVersionUID = 1L;

        private final DefaultTableCellRenderer delegate;

        private MatrixCellRenderer(DefaultTableCellRenderer delegate) {
            this.delegate = delegate;
        }

        @Override
        public Component getTableCellRendererComponent(
                JTable table,
                Object value,
                boolean isSelected,
                boolean hasFocus,
                int row,
                int column
        ) {
            Component comp = delegate.getTableCellRendererComponent(
                    table,
                    value,
                    isSelected,
                    hasFocus,
                    row,
                    column
            );
            if (!isSelected) {
                comp.setBackground(column == 0 ? ROW_HEADER_BACKGROUND : table.getBackground());
            }
            return comp;
        }
    }
}
