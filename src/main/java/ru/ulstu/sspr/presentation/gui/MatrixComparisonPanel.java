package ru.ulstu.sspr.presentation.gui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.io.File;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Objects;
import java.util.Queue;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.filechooser.FileNameExtensionFilter;

import ru.ulstu.sspr.application.dto.CompareFilesRequest;
import ru.ulstu.sspr.application.dto.CompareFilesResponse;
import ru.ulstu.sspr.application.dto.ComparePhase;
import ru.ulstu.sspr.application.dto.CompareProgress;
import ru.ulstu.sspr.application.dto.RowMatch;
import ru.ulstu.sspr.application.interactor.CompareMatrixFilesInteractor;
import ru.ulstu.sspr.presentation.common.MatrixTextFormatter;

/**
 * GUI tab for streaming row-by-row comparison of two text-file matrices
 * with real-time match notifications strictly inside the graphical interface.
 */
final class MatrixComparisonPanel extends JPanel {
    private static final long serialVersionUID = 1L;

    private static final int PANEL_GAP = 8;
    private static final int OUTER_PADDING_Y = 10;
    private static final int OUTER_PADDING_X = 12;
    private static final int CELL_PADDING = 4;
    private static final int CONTROL_HEIGHT = 26;
    private static final int BROWSE_BUTTON_WIDTH = 108;
    private static final int ACTION_BUTTON_WIDTH = 136;
    private static final int PROGRESS_BAR_WIDTH = 240;
    private static final int PROGRESS_BAR_HEIGHT = 22;
    private static final int PROGRESS_MAX = 100;
    private static final int FLUSH_INTERVAL_MS = 50;
    private static final int MAX_BATCH_PER_TICK = 250;
    private static final int LOG_FONT_SIZE = 12;

    private static final Color CARD_BORDER_COLOR = new Color(214, 218, 224);

    private static final String LABEL_FIRST_FILE = "Файл 1";
    private static final String LABEL_SECOND_FILE = "Файл 2";
    private static final String BTN_BROWSE = "Выбрать...";
    private static final String BTN_COMPARE = "Сравнить";
    private static final String BTN_COMPARING = "Сравниваю...";
    private static final String BTN_CANCEL = "Отменить";
    private static final String BTN_CLEAR = "Очистить";

    private static final String TOOLTIP_COMPARE = "Запустить построчное сравнение двух файлов в фоновом потоке";
    private static final String TOOLTIP_CANCEL = "Прервать текущее сравнение файлов";
    private static final String TOOLTIP_CLEAR = "Очистить журнал уведомлений о совпадениях";

    private static final String FILE_FILTER_DESC = "Текстовые файлы матриц (*.txt)";
    private static final String FILE_FILTER_EXT = "txt";
    private static final String MATCH_COUNTER_FORMAT = "Найдено совпадений: %d";
    private static final String MATCH_LINE_FORMAT =
            "Совпадение #%d: строка №%d (файл 1) совпадает со строкой №%d (файл 2)%n";

    private static final String STATUS_READY = "Выберите два текстовых файла матриц для построчного сравнения.";
    private static final String STATUS_INDEXING_FORMAT = "Индексация файла 1: обработано %d строк (%d%%)";
    private static final String STATUS_COMPARING_FORMAT = "Сравнение файла 2: обработано %d строк (%d%%)";
    private static final String STATUS_DONE_FORMAT =
            "Сравнение завершено: файл 1 (%d строк), файл 2 (%d строк), совпадений: %d за %s";
    private static final String STATUS_CANCELLED = "Сравнение файлов отменено пользователем.";

    private static final String PROGRESS_EMPTY = "";
    private static final String PROGRESS_ZERO = "0%";
    private static final String PROGRESS_FULL = "100%";
    private static final String PERCENT_SUFFIX = "%";

    private static final String DIALOG_ERROR_TITLE = "Ошибка";
    private static final String ERR_NULL_INTERACTOR = "compareInteractor must not be null";
    private static final String ERR_FILES_REQUIRED = "Укажите оба текстовых файла матриц для сравнения.";
    private static final String ERR_COMPARE_FAILED_FORMAT = "Ошибка сравнения файлов: %s";
    private static final String COMPARATOR_THREAD_NAME = "matrix-file-comparator-worker";

    private final transient CompareMatrixFilesInteractor compareInteractor;
    private final transient Queue<RowMatch> pendingMatches = new ConcurrentLinkedQueue<>();
    private final transient AtomicLong displayedMatchCount = new AtomicLong(0L);
    private final transient AtomicInteger lastReportedPercent = new AtomicInteger(-1);

    private final JTextField firstFileField = new JTextField();
    private final JTextField secondFileField = new JTextField();
    private final JButton browseFirstButton = new JButton(BTN_BROWSE);
    private final JButton browseSecondButton = new JButton(BTN_BROWSE);
    private final JButton compareButton = new JButton(BTN_COMPARE);
    private final JButton cancelButton = new JButton(BTN_CANCEL);
    private final JButton clearButton = new JButton(BTN_CLEAR);
    private final JLabel matchCounterLabel = new JLabel(String.format(Locale.ROOT, MATCH_COUNTER_FORMAT, 0));
    private final JTextArea notificationsArea = new JTextArea();
    private final JLabel statusLabel = new JLabel(STATUS_READY);
    private final JProgressBar progressBar = new JProgressBar(0, PROGRESS_MAX);
    private final Timer matchFlushTimer;

    private transient Thread activeCompareThread;

    MatrixComparisonPanel(CompareMatrixFilesInteractor compareInteractor) {
        super(new BorderLayout(PANEL_GAP, PANEL_GAP));
        this.compareInteractor = Objects.requireNonNull(compareInteractor, ERR_NULL_INTERACTOR);
        this.matchFlushTimer = new Timer(FLUSH_INTERVAL_MS, event -> flushPendingMatches());

        configureComponents();
        buildLayout();
        bindEvents();
    }

    private static String extractErrorMessage(RuntimeException error) {
        return error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage();
    }

    void suggestSavedFile(Path savedPath) {
        if (savedPath == null) {
            return;
        }
        String text = savedPath.toAbsolutePath().toString();
        if (firstFileField.getText().trim().isEmpty()) {
            firstFileField.setText(text);
        } else if (secondFileField.getText().trim().isEmpty()
                && !firstFileField.getText().trim().equals(text)) {
            secondFileField.setText(text);
        }
    }

    void cancelActiveComparison() {
        Thread worker = activeCompareThread;
        if (worker != null) {
            worker.interrupt();
        }
        matchFlushTimer.stop();
    }

    private void configureComponents() {
        Dimension browseSize = new Dimension(BROWSE_BUTTON_WIDTH, CONTROL_HEIGHT);
        browseFirstButton.setPreferredSize(browseSize);
        browseSecondButton.setPreferredSize(browseSize);

        Dimension actionSize = new Dimension(ACTION_BUTTON_WIDTH, CONTROL_HEIGHT);
        compareButton.setPreferredSize(actionSize);
        cancelButton.setPreferredSize(actionSize);
        clearButton.setPreferredSize(actionSize);

        compareButton.setToolTipText(TOOLTIP_COMPARE);
        cancelButton.setToolTipText(TOOLTIP_CANCEL);
        clearButton.setToolTipText(TOOLTIP_CLEAR);
        cancelButton.setEnabled(false);

        notificationsArea.setEditable(false);
        notificationsArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, LOG_FONT_SIZE));

        progressBar.setStringPainted(true);
        progressBar.setString(PROGRESS_EMPTY);
        progressBar.setPreferredSize(new Dimension(PROGRESS_BAR_WIDTH, PROGRESS_BAR_HEIGHT));
    }

    private void buildLayout() {
        setBorder(BorderFactory.createEmptyBorder(PANEL_GAP, 0, 0, 0));

        add(buildFilesCard(), BorderLayout.NORTH);
        add(buildLogPanel(), BorderLayout.CENTER);
        add(buildStatusBar(), BorderLayout.SOUTH);
    }

    private JPanel buildFilesCard() {
        JPanel card = new JPanel(new GridBagLayout());
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(CARD_BORDER_COLOR),
                BorderFactory.createEmptyBorder(OUTER_PADDING_Y, OUTER_PADDING_X, OUTER_PADDING_Y, OUTER_PADDING_X)
        ));

        addFileRow(card, 0, LABEL_FIRST_FILE, firstFileField, browseFirstButton);
        addFileRow(card, 1, LABEL_SECOND_FILE, secondFileField, browseSecondButton);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, PANEL_GAP, 0));
        actions.add(compareButton);
        actions.add(cancelButton);
        actions.add(clearButton);

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = 2;
        gbc.gridwidth = 3;
        gbc.anchor = GridBagConstraints.WEST;
        gbc.insets = new Insets(CELL_PADDING, 0, 0, 0);
        card.add(actions, gbc);

        return card;
    }

    private void addFileRow(JPanel card, int row, String label, JTextField field, JButton browseButton) {
        GridBagConstraints labelGbc = new GridBagConstraints();
        labelGbc.gridx = 0;
        labelGbc.gridy = row;
        labelGbc.anchor = GridBagConstraints.WEST;
        labelGbc.insets = new Insets(CELL_PADDING, 0, CELL_PADDING, PANEL_GAP);
        card.add(new JLabel(label), labelGbc);

        GridBagConstraints fieldGbc = new GridBagConstraints();
        fieldGbc.gridx = 1;
        fieldGbc.gridy = row;
        fieldGbc.weightx = 1.0;
        fieldGbc.fill = GridBagConstraints.HORIZONTAL;
        fieldGbc.insets = new Insets(CELL_PADDING, 0, CELL_PADDING, PANEL_GAP);
        card.add(field, fieldGbc);

        GridBagConstraints btnGbc = new GridBagConstraints();
        btnGbc.gridx = 2;
        btnGbc.gridy = row;
        btnGbc.insets = new Insets(CELL_PADDING, 0, CELL_PADDING, 0);
        card.add(browseButton, btnGbc);
    }

    private JPanel buildLogPanel() {
        JPanel panel = new JPanel(new BorderLayout(PANEL_GAP, CELL_PADDING));
        panel.add(matchCounterLabel, BorderLayout.NORTH);
        panel.add(new JScrollPane(notificationsArea), BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildStatusBar() {
        JPanel panel = new JPanel(new BorderLayout(PANEL_GAP, 0));
        panel.add(statusLabel, BorderLayout.CENTER);
        panel.add(progressBar, BorderLayout.EAST);
        return panel;
    }

    private void bindEvents() {
        browseFirstButton.addActionListener(event -> chooseFileInto(firstFileField));
        browseSecondButton.addActionListener(event -> chooseFileInto(secondFileField));
        compareButton.addActionListener(event -> startComparison());
        cancelButton.addActionListener(event -> cancelActiveComparison());
        clearButton.addActionListener(event -> clearNotifications());
    }

    private void chooseFileInto(JTextField targetField) {
        JFileChooser chooser = new JFileChooser();
        chooser.setFileFilter(new FileNameExtensionFilter(FILE_FILTER_DESC, FILE_FILTER_EXT));
        String existing = targetField.getText().trim();
        if (!existing.isEmpty()) {
            File parent = Path.of(existing).toFile().getParentFile();
            if (parent != null && parent.isDirectory()) {
                chooser.setCurrentDirectory(parent);
            }
        }
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            targetField.setText(chooser.getSelectedFile().getAbsolutePath());
        }
    }

    private void clearNotifications() {
        pendingMatches.clear();
        displayedMatchCount.set(0L);
        notificationsArea.setText(PROGRESS_EMPTY);
        matchCounterLabel.setText(String.format(Locale.ROOT, MATCH_COUNTER_FORMAT, 0));
    }

    private void startComparison() {
        String firstText = firstFileField.getText().trim();
        String secondText = secondFileField.getText().trim();
        if (firstText.isEmpty() || secondText.isEmpty()) {
            showError(ERR_FILES_REQUIRED);
            return;
        }

        CompareFilesRequest request = new CompareFilesRequest(Path.of(firstText), Path.of(secondText));
        clearNotifications();
        setComparisonBusy(true);
        lastReportedPercent.set(-1);
        progressBar.setValue(0);
        progressBar.setString(PROGRESS_ZERO);
        matchFlushTimer.start();

        Thread worker = new Thread(() -> runCompareWorker(request), COMPARATOR_THREAD_NAME);
        worker.setDaemon(true);
        activeCompareThread = worker;
        worker.start();
    }

    private void runCompareWorker(CompareFilesRequest request) {
        try {
            CompareFilesResponse response = compareInteractor.execute(
                    request,
                    pendingMatches::add,
                    this::scheduleProgressUpdate
            );
            SwingUtilities.invokeLater(() -> onComparisonSucceeded(response));
        } catch (CancellationException e) {
            SwingUtilities.invokeLater(this::onComparisonCancelled);
        } catch (RuntimeException e) {
            SwingUtilities.invokeLater(() -> onComparisonFailed(e));
        }
    }

    private void scheduleProgressUpdate(CompareProgress progress) {
        int previous = lastReportedPercent.get();
        if (progress.percent() != previous && lastReportedPercent.compareAndSet(previous, progress.percent())) {
            SwingUtilities.invokeLater(() -> updateProgressUi(progress));
        }
    }

    private void updateProgressUi(CompareProgress progress) {
        progressBar.setValue(progress.percent());
        progressBar.setString(progress.percent() + PERCENT_SUFFIX);
        String template = progress.phase() == ComparePhase.INDEXING_FIRST
                ? STATUS_INDEXING_FORMAT
                : STATUS_COMPARING_FORMAT;
        statusLabel.setText(String.format(Locale.ROOT, template, progress.processedRows(), progress.percent()));
    }

    private void flushPendingMatches() {
        if (pendingMatches.isEmpty()) {
            return;
        }

        StringBuilder batch = new StringBuilder();
        int drained = 0;
        while (drained < MAX_BATCH_PER_TICK) {
            RowMatch match = pendingMatches.poll();
            if (match == null) {
                break;
            }
            long sequence = displayedMatchCount.incrementAndGet();
            batch.append(String.format(
                    Locale.ROOT,
                    MATCH_LINE_FORMAT,
                    sequence,
                    match.firstMatrixRow(),
                    match.secondMatrixRow()
            ));
            drained++;
        }

        if (!batch.isEmpty()) {
            notificationsArea.append(batch.toString());
            notificationsArea.setCaretPosition(notificationsArea.getDocument().getLength());
            matchCounterLabel.setText(String.format(Locale.ROOT, MATCH_COUNTER_FORMAT, displayedMatchCount.get()));
        }
    }

    private void flushAllRemainingMatches() {
        while (!pendingMatches.isEmpty()) {
            flushPendingMatches();
        }
    }

    private void onComparisonSucceeded(CompareFilesResponse response) {
        activeCompareThread = null;
        matchFlushTimer.stop();
        flushAllRemainingMatches();

        setComparisonBusy(false);
        progressBar.setValue(PROGRESS_MAX);
        progressBar.setString(PROGRESS_FULL);
        statusLabel.setText(String.format(
                Locale.ROOT,
                STATUS_DONE_FORMAT,
                response.firstFileRows(),
                response.secondFileRows(),
                response.matchesFound(),
                MatrixTextFormatter.formatDuration(response.elapsedNanos())
        ));
    }

    private void onComparisonCancelled() {
        activeCompareThread = null;
        matchFlushTimer.stop();
        flushAllRemainingMatches();

        setComparisonBusy(false);
        progressBar.setValue(0);
        progressBar.setString(PROGRESS_EMPTY);
        statusLabel.setText(STATUS_CANCELLED);
    }

    private void onComparisonFailed(RuntimeException error) {
        activeCompareThread = null;
        matchFlushTimer.stop();
        flushAllRemainingMatches();

        setComparisonBusy(false);
        progressBar.setValue(0);
        progressBar.setString(PROGRESS_EMPTY);
        showError(String.format(Locale.ROOT, ERR_COMPARE_FAILED_FORMAT, extractErrorMessage(error)));
    }

    private void setComparisonBusy(boolean busy) {
        compareButton.setEnabled(!busy);
        compareButton.setText(busy ? BTN_COMPARING : BTN_COMPARE);
        cancelButton.setEnabled(busy);
        browseFirstButton.setEnabled(!busy);
        browseSecondButton.setEnabled(!busy);
    }

    private void showError(String message) {
        JOptionPane.showMessageDialog(this, message, DIALOG_ERROR_TITLE, JOptionPane.ERROR_MESSAGE);
    }
}
