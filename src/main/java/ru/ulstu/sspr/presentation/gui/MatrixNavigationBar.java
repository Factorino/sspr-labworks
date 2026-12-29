package ru.ulstu.sspr.presentation.gui;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.util.Locale;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;

import ru.ulstu.sspr.domain.model.Matrix;

/**
 * Column-window pagination bar with step tooltips and direct cell jump controls.
 */
final class MatrixNavigationBar extends JPanel {
    private static final long serialVersionUID = 1L;

    private static final int PANEL_GAP = 8;
    private static final int CELL_PADDING = 4;
    private static final int JUMP_FIELD_COLUMNS = 6;

    private static final String BTN_FIRST_COLS = "«";
    private static final String BTN_PREV_COLS = "‹";
    private static final String BTN_NEXT_COLS = "›";
    private static final String BTN_LAST_COLS = "»";
    private static final String BTN_JUMP = "Перейти";

    private static final String TOOLTIP_FIRST_COLS = "Перейти к первому столбцу (C1)";
    private static final String TOOLTIP_PREV_COLS_FORMAT = "Сдвинуть окно столбцов влево на %d столбцов";
    private static final String TOOLTIP_NEXT_COLS_FORMAT = "Сдвинуть окно столбцов вправо на %d столбцов";
    private static final String TOOLTIP_LAST_COLS = "Перейти к последним столбцам матрицы";
    private static final String TOOLTIP_JUMP = "Перейти к указанной строке и столбцу (нумерация с 1)";

    private static final String LABEL_JUMP_ROW = "Строка:";
    private static final String LABEL_JUMP_COL = "Столбец:";
    private static final String WINDOW_INFO_EMPTY = "Матрица не загружена";
    private static final String WINDOW_INFO_FORMAT =
            "Столбцы %d–%d из %d (шаг %d)  ·  Строк: %d";
    private static final String ERR_JUMP_OUT_OF_RANGE_FORMAT =
            "Укажите строку в диапазоне 1–%d и столбец в диапазоне 1–%d.";

    private final JButton firstColsButton = new JButton(BTN_FIRST_COLS);
    private final JButton prevColsButton = new JButton(BTN_PREV_COLS);
    private final JButton nextColsButton = new JButton(BTN_NEXT_COLS);
    private final JButton lastColsButton = new JButton(BTN_LAST_COLS);
    private final JLabel windowInfoLabel = new JLabel(WINDOW_INFO_EMPTY);

    private final JTextField jumpRowField = new JTextField(JUMP_FIELD_COLUMNS);
    private final JTextField jumpColField = new JTextField(JUMP_FIELD_COLUMNS);
    private final JButton jumpButton = new JButton(BTN_JUMP);

    MatrixNavigationBar(int windowStepColumns) {
        super(new BorderLayout(PANEL_GAP, 0));
        configureTooltips(windowStepColumns);
        buildControls();
    }

    void onFirstColumns(Runnable listener) {
        firstColsButton.addActionListener(event -> listener.run());
    }

    void onPreviousColumns(Runnable listener) {
        prevColsButton.addActionListener(event -> listener.run());
    }

    void onNextColumns(Runnable listener) {
        nextColsButton.addActionListener(event -> listener.run());
    }

    void onLastColumns(Runnable listener) {
        lastColsButton.addActionListener(event -> listener.run());
    }

    void onJump(Runnable listener) {
        jumpButton.addActionListener(event -> listener.run());
    }

    void updateState(Matrix matrix, MatrixTableModel tableModel) {
        boolean loaded = matrix != null;
        int offset = tableModel.columnOffset();
        int maxOffset = tableModel.maxColumnOffset();

        firstColsButton.setEnabled(loaded && offset > 0);
        prevColsButton.setEnabled(loaded && offset > 0);
        nextColsButton.setEnabled(loaded && offset < maxOffset);
        lastColsButton.setEnabled(loaded && offset < maxOffset);
        jumpRowField.setEnabled(loaded);
        jumpColField.setEnabled(loaded);
        jumpButton.setEnabled(loaded);

        if (!loaded) {
            windowInfoLabel.setText(WINDOW_INFO_EMPTY);
            return;
        }

        int startCol = offset + 1;
        int endCol = offset + tableModel.visibleDataColumnCount();
        windowInfoLabel.setText(String.format(
                Locale.ROOT,
                WINDOW_INFO_FORMAT,
                startCol,
                endCol,
                matrix.cols(),
                tableModel.maxVisibleColumns(),
                matrix.rows()
        ));
    }

    CellTarget parseJumpTarget(Matrix matrix) {
        int maxRows = matrix.rows();
        int maxCols = matrix.cols();
        try {
            int rowOneBased = Integer.parseInt(jumpRowField.getText().trim());
            int colOneBased = Integer.parseInt(jumpColField.getText().trim());
            if (rowOneBased < 1 || rowOneBased > maxRows || colOneBased < 1 || colOneBased > maxCols) {
                throw new IllegalArgumentException(
                        String.format(Locale.ROOT, ERR_JUMP_OUT_OF_RANGE_FORMAT, maxRows, maxCols)
                );
            }
            return new CellTarget(rowOneBased, colOneBased);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(
                    String.format(Locale.ROOT, ERR_JUMP_OUT_OF_RANGE_FORMAT, maxRows, maxCols),
                    e
            );
        }
    }

    private void configureTooltips(int windowStepColumns) {
        firstColsButton.setToolTipText(TOOLTIP_FIRST_COLS);
        prevColsButton.setToolTipText(String.format(Locale.ROOT, TOOLTIP_PREV_COLS_FORMAT, windowStepColumns));
        nextColsButton.setToolTipText(String.format(Locale.ROOT, TOOLTIP_NEXT_COLS_FORMAT, windowStepColumns));
        lastColsButton.setToolTipText(TOOLTIP_LAST_COLS);
        jumpButton.setToolTipText(TOOLTIP_JUMP);
    }

    private void buildControls() {
        JPanel windowControls = new JPanel(new FlowLayout(FlowLayout.LEFT, CELL_PADDING, 0));
        windowControls.add(firstColsButton);
        windowControls.add(prevColsButton);
        windowControls.add(nextColsButton);
        windowControls.add(lastColsButton);
        windowControls.add(windowInfoLabel);

        JPanel jumpControls = new JPanel(new FlowLayout(FlowLayout.RIGHT, CELL_PADDING, 0));
        jumpControls.add(new JLabel(LABEL_JUMP_ROW));
        jumpControls.add(jumpRowField);
        jumpControls.add(new JLabel(LABEL_JUMP_COL));
        jumpControls.add(jumpColField);
        jumpControls.add(jumpButton);

        add(windowControls, BorderLayout.WEST);
        add(jumpControls, BorderLayout.EAST);
    }

    record CellTarget(int rowOneBased, int colOneBased) {
    }
}
