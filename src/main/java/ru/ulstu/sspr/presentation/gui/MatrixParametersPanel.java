package ru.ulstu.sspr.presentation.gui;

import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSeparator;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import ru.ulstu.sspr.domain.model.MatrixGenerationSpec;

/**
 * Cleanly grouped parameter form and action toolbar for matrix generation and row sorting.
 */
final class MatrixParametersPanel extends JPanel {
    private static final long serialVersionUID = 1L;

    private static final int OUTER_PADDING_Y = 10;
    private static final int OUTER_PADDING_X = 12;
    private static final int CELL_PADDING = 4;
    private static final int LABEL_GAP = 10;
    private static final int GROUP_GAP = 16;
    private static final int CONTROL_HEIGHT = 26;
    private static final int CONTROL_WIDTH = 164;
    private static final int DIM_FIELD_WIDTH = 74;
    private static final int CROSS_LABEL_WIDTH = 16;
    private static final int ACTION_BUTTON_WIDTH = 148;
    private static final int ACTION_GAP = 8;
    private static final Color CARD_BORDER_COLOR = new Color(214, 218, 224);

    private static final String LABEL_MIN_VALUE = "Минимальное число";
    private static final String LABEL_MAX_VALUE = "Максимальное число";
    private static final String LABEL_FRACTIONAL = "Тип чисел";
    private static final String LABEL_PRESET = "Пресет размера";
    private static final String LABEL_DIMENSIONS = "Размеры матрицы";
    private static final String LABEL_DIMENSIONS_CROSS = "×";

    private static final String OPTION_INTEGER = "Целые";
    private static final String OPTION_FRACTIONAL = "Дробные";

    private static final String DEFAULT_MIN_VALUE = "-100";
    private static final String DEFAULT_MAX_VALUE = "100";
    private static final String DEFAULT_ROWS = "1000";
    private static final String DEFAULT_COLS = "1000";

    private static final String BTN_GENERATE = "Сгенерировать";
    private static final String BTN_GENERATING = "Выполняю...";
    private static final String BTN_CANCEL = "Отменить";
    private static final String BTN_SORT = "Упорядочить строки";
    private static final String BTN_SORTING = "Сортирую...";
    private static final String BTN_SAVE = "Сохранить в файл";
    private static final String BTN_SAVING = "Сохраняю...";

    private static final String TOOLTIP_GENERATE = "Сгенерировать матрицу в отдельном фоновом потоке";
    private static final String TOOLTIP_SORT = "Упорядочить строки матрицы по возрастанию первых элементов";
    private static final String TOOLTIP_SAVE = "Сохранить текущую матрицу в текстовый файл";
    private static final String TOOLTIP_CANCEL = "Прервать текущую операцию";
    private static final String TOOLTIP_NUMBER_TYPE = "Выбор генерации целых или дробных чисел";
    private static final String TOOLTIP_PRESET = "Быстрый выбор стандартного или увеличенного размера матрицы";

    private static final String ERR_INVALID_NUMBER_FORMAT =
            "Проверьте корректность числовых полей (размеры — целые > 0, границы — конечные числа).";

    private final JTextField minValueField = new JTextField(DEFAULT_MIN_VALUE);
    private final JTextField maxValueField = new JTextField(DEFAULT_MAX_VALUE);
    private final JComboBox<String> fractionalComboBox = new JComboBox<>(
            new String[]{OPTION_INTEGER, OPTION_FRACTIONAL}
    );
    private final JComboBox<SizePreset> sizePresetComboBox = new JComboBox<>(SizePreset.values());
    private final JTextField rowsField = new JTextField(DEFAULT_ROWS);
    private final JTextField colsField = new JTextField(DEFAULT_COLS);

    private final JButton generateButton = new JButton(BTN_GENERATE);
    private final JButton sortButton = new JButton(BTN_SORT);
    private final JButton saveButton = new JButton(BTN_SAVE);
    private final JButton cancelButton = new JButton(BTN_CANCEL);

    private boolean updatingDimensionsFromPreset;

    MatrixParametersPanel() {
        super(new GridBagLayout());
        configureAppearance();
        bindPresetSync();
        buildGroupedLayout();
    }

    private static void addLabeledRow(
            JPanel target,
            int row,
            String labelText,
            Component control
    ) {
        GridBagConstraints labelGbc = new GridBagConstraints();
        labelGbc.gridy = row;
        labelGbc.gridx = 0;
        labelGbc.insets = new Insets(CELL_PADDING, 0, CELL_PADDING, LABEL_GAP);
        labelGbc.anchor = GridBagConstraints.WEST;
        target.add(new JLabel(labelText), labelGbc);

        GridBagConstraints controlGbc = new GridBagConstraints();
        controlGbc.gridy = row;
        controlGbc.gridx = 1;
        controlGbc.insets = new Insets(CELL_PADDING, 0, CELL_PADDING, 0);
        controlGbc.anchor = GridBagConstraints.WEST;
        controlGbc.fill = GridBagConstraints.HORIZONTAL;
        target.add(control, controlGbc);
    }

    void onGenerate(Runnable listener) {
        generateButton.addActionListener(event -> listener.run());
    }

    void onCancel(Runnable listener) {
        cancelButton.addActionListener(event -> listener.run());
    }

    void onSort(Runnable listener) {
        sortButton.addActionListener(event -> listener.run());
    }

    void onSave(Runnable listener) {
        saveButton.addActionListener(event -> listener.run());
    }

    void setGenerationBusy(boolean busy, boolean hasMatrix) {
        generateButton.setEnabled(!busy);
        generateButton.setText(busy ? BTN_GENERATING : BTN_GENERATE);
        cancelButton.setEnabled(busy);
        sortButton.setEnabled(!busy && hasMatrix);
        saveButton.setEnabled(!busy && hasMatrix);
    }

    void setSortingBusy(boolean busy, boolean hasMatrix) {
        generateButton.setEnabled(!busy);
        sortButton.setEnabled(!busy && hasMatrix);
        sortButton.setText(busy ? BTN_SORTING : BTN_SORT);
        saveButton.setEnabled(!busy && hasMatrix);
    }

    void setSavingBusy(boolean busy, boolean hasMatrix) {
        generateButton.setEnabled(!busy);
        sortButton.setEnabled(!busy && hasMatrix);
        saveButton.setEnabled(!busy && hasMatrix);
        saveButton.setText(busy ? BTN_SAVING : BTN_SAVE);
        cancelButton.setEnabled(busy);
    }

    MatrixGenerationSpec parseGenerationSpec() {
        try {
            double minValue = Double.parseDouble(minValueField.getText().trim().replace(',', '.'));
            double maxValue = Double.parseDouble(maxValueField.getText().trim().replace(',', '.'));
            int rows = Integer.parseInt(rowsField.getText().trim());
            int cols = Integer.parseInt(colsField.getText().trim());
            boolean fractional = fractionalComboBox.getSelectedIndex() == 1;

            return MatrixGenerationSpec.of(rows, cols, minValue, maxValue, fractional);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(ERR_INVALID_NUMBER_FORMAT, e);
        }
    }

    private void configureAppearance() {
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(CARD_BORDER_COLOR),
                BorderFactory.createEmptyBorder(OUTER_PADDING_Y, OUTER_PADDING_X, OUTER_PADDING_Y, OUTER_PADDING_X)
        ));

        Dimension fullControlSize = new Dimension(CONTROL_WIDTH, CONTROL_HEIGHT);
        Dimension dimFieldSize = new Dimension(DIM_FIELD_WIDTH, CONTROL_HEIGHT);

        minValueField.setPreferredSize(fullControlSize);
        maxValueField.setPreferredSize(fullControlSize);
        fractionalComboBox.setPreferredSize(fullControlSize);
        fractionalComboBox.setToolTipText(TOOLTIP_NUMBER_TYPE);
        sizePresetComboBox.setPreferredSize(fullControlSize);
        rowsField.setPreferredSize(dimFieldSize);
        colsField.setPreferredSize(dimFieldSize);

        sizePresetComboBox.setSelectedItem(SizePreset.SIZE_1000);
        sizePresetComboBox.setToolTipText(TOOLTIP_PRESET);

        Dimension actionSize = new Dimension(ACTION_BUTTON_WIDTH, CONTROL_HEIGHT);
        generateButton.setPreferredSize(actionSize);
        sortButton.setPreferredSize(actionSize);
        saveButton.setPreferredSize(actionSize);
        cancelButton.setPreferredSize(actionSize);

        generateButton.setToolTipText(TOOLTIP_GENERATE);
        sortButton.setToolTipText(TOOLTIP_SORT);
        saveButton.setToolTipText(TOOLTIP_SAVE);
        cancelButton.setToolTipText(TOOLTIP_CANCEL);
        cancelButton.setEnabled(false);
        sortButton.setEnabled(false);
        saveButton.setEnabled(false);
    }

    private void bindPresetSync() {
        sizePresetComboBox.addActionListener(event -> applySelectedPreset());

        DocumentListener customSizeWatcher = new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                markCustomPresetIfEdited();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                markCustomPresetIfEdited();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                markCustomPresetIfEdited();
            }
        };
        rowsField.getDocument().addDocumentListener(customSizeWatcher);
        colsField.getDocument().addDocumentListener(customSizeWatcher);
    }

    private void applySelectedPreset() {
        SizePreset selected = (SizePreset) sizePresetComboBox.getSelectedItem();
        if (selected == null || selected.size() <= 0) {
            return;
        }
        updatingDimensionsFromPreset = true;
        try {
            String value = Integer.toString(selected.size());
            rowsField.setText(value);
            colsField.setText(value);
        } finally {
            updatingDimensionsFromPreset = false;
        }
    }

    private void markCustomPresetIfEdited() {
        if (!updatingDimensionsFromPreset && sizePresetComboBox.getSelectedItem() != SizePreset.CUSTOM) {
            sizePresetComboBox.setSelectedItem(SizePreset.CUSTOM);
        }
    }

    private void buildGroupedLayout() {
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridy = 0;
        gbc.fill = GridBagConstraints.VERTICAL;
        gbc.anchor = GridBagConstraints.NORTHWEST;

        gbc.gridx = 0;
        gbc.insets = new Insets(0, 0, 0, GROUP_GAP);
        add(buildRangeGroup(), gbc);

        gbc.gridx = 1;
        gbc.insets = new Insets(0, 0, 0, GROUP_GAP);
        add(new JSeparator(SwingConstants.VERTICAL), gbc);

        gbc.gridx = 2;
        gbc.insets = new Insets(0, 0, 0, GROUP_GAP);
        add(buildSizeGroup(), gbc);

        gbc.gridx = 3;
        gbc.insets = new Insets(0, 0, 0, GROUP_GAP);
        add(new JSeparator(SwingConstants.VERTICAL), gbc);

        gbc.gridx = 4;
        gbc.weightx = 1.0;
        gbc.insets = new Insets(0, 0, 0, 0);
        add(buildActionsGroup(), gbc);
    }

    private JPanel buildRangeGroup() {
        JPanel group = new JPanel(new GridBagLayout());
        addLabeledRow(group, 0, LABEL_MIN_VALUE, minValueField);
        addLabeledRow(group, 1, LABEL_MAX_VALUE, maxValueField);
        addLabeledRow(group, 2, LABEL_FRACTIONAL, fractionalComboBox);
        return group;
    }

    private JPanel buildSizeGroup() {
        JPanel group = new JPanel(new GridBagLayout());
        addLabeledRow(group, 0, LABEL_PRESET, sizePresetComboBox);
        addLabeledRow(group, 1, LABEL_DIMENSIONS, buildDimensionsInput());
        return group;
    }

    private JPanel buildDimensionsInput() {
        JPanel box = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridy = 0;
        gbc.anchor = GridBagConstraints.WEST;

        gbc.gridx = 0;
        box.add(rowsField, gbc);

        JLabel crossLabel = new JLabel(LABEL_DIMENSIONS_CROSS, SwingConstants.CENTER);
        crossLabel.setPreferredSize(new Dimension(CROSS_LABEL_WIDTH, CONTROL_HEIGHT));
        gbc.gridx = 1;
        box.add(crossLabel, gbc);

        gbc.gridx = 2;
        box.add(colsField, gbc);
        return box;
    }

    private JPanel buildActionsGroup() {
        JPanel group = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.anchor = GridBagConstraints.WEST;

        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.insets = new Insets(CELL_PADDING, 0, CELL_PADDING, ACTION_GAP);
        group.add(generateButton, gbc);

        gbc.gridx = 1;
        gbc.insets = new Insets(CELL_PADDING, 0, CELL_PADDING, 0);
        group.add(sortButton, gbc);

        gbc.gridx = 0;
        gbc.gridy = 1;
        gbc.insets = new Insets(CELL_PADDING, 0, CELL_PADDING, ACTION_GAP);
        group.add(saveButton, gbc);

        gbc.gridx = 1;
        gbc.insets = new Insets(CELL_PADDING, 0, CELL_PADDING, 0);
        group.add(cancelButton, gbc);
        return group;
    }

    private enum SizePreset {
        SIZE_1000("1 000 × 1 000", 1_000),
        SIZE_5000("5 000 × 5 000", 5_000),
        SIZE_10000("10 000 × 10 000", 10_000),
        SIZE_20000("20 000 × 20 000", 20_000),
        SIZE_30000("30 000 × 30 000", 30_000),
        SIZE_50000("50 000 × 50 000", 50_000),
        CUSTOM("Свой размер", -1);

        private final String displayName;
        private final int size;

        SizePreset(String displayName, int size) {
            this.displayName = displayName;
            this.size = size;
        }

        int size() {
            return size;
        }

        @Override
        public String toString() {
            return displayName;
        }
    }
}
