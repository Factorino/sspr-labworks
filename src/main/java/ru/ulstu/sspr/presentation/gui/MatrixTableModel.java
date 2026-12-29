package ru.ulstu.sspr.presentation.gui;

import java.util.Locale;
import javax.swing.table.AbstractTableModel;

import ru.ulstu.sspr.domain.model.Matrix;
import ru.ulstu.sspr.presentation.common.MatrixTextFormatter;

/**
 * Virtualized {@link AbstractTableModel} rendering all rows of arbitrarily large
 * matrices with a sliding column window to avoid creating tens of thousands of
 * Swing {@code TableColumn} objects.
 */
public final class MatrixTableModel extends AbstractTableModel {
    public static final int DEFAULT_WINDOW_COLUMNS = 100;

    private static final long serialVersionUID = 1L;
    private static final int ROW_INDEX_COLUMN = 0;
    private static final int DATA_COLUMN_OFFSET = 1;
    private static final String ROW_HEADER_LABEL = "Строка";
    private static final String COLUMN_HEADER_FORMAT = "C%d";
    private static final String ERR_NON_POSITIVE_WINDOW = "maxVisibleColumns must be positive";

    private final int maxVisibleColumns;
    private transient Matrix matrix;
    private int columnOffset;

    public MatrixTableModel() {
        this(DEFAULT_WINDOW_COLUMNS);
    }

    public MatrixTableModel(int maxVisibleColumns) {
        if (maxVisibleColumns <= 0) {
            throw new IllegalArgumentException(ERR_NON_POSITIVE_WINDOW);
        }
        this.maxVisibleColumns = maxVisibleColumns;
    }

    public void setMatrix(Matrix matrix) {
        this.matrix = matrix;
        this.columnOffset = 0;
        fireTableStructureChanged();
    }

    public Matrix matrix() {
        return matrix;
    }

    public int columnOffset() {
        return columnOffset;
    }

    public int maxVisibleColumns() {
        return maxVisibleColumns;
    }

    public int visibleDataColumnCount() {
        if (matrix == null) {
            return 0;
        }
        return Math.min(maxVisibleColumns, matrix.cols() - columnOffset);
    }

    public int maxColumnOffset() {
        if (matrix == null) {
            return 0;
        }
        return Math.max(0, matrix.cols() - maxVisibleColumns);
    }

    public void setColumnOffset(int requestedOffset) {
        int clamped = Math.max(0, Math.min(requestedOffset, maxColumnOffset()));
        if (clamped != this.columnOffset) {
            this.columnOffset = clamped;
            fireTableStructureChanged();
        }
    }

    public void shiftColumnWindow(int delta) {
        setColumnOffset(columnOffset + delta);
    }

    public int toTableColumnIndex(int zeroBasedMatrixCol) {
        return DATA_COLUMN_OFFSET + (zeroBasedMatrixCol - columnOffset);
    }

    @Override
    public int getRowCount() {
        return matrix == null ? 0 : matrix.rows();
    }

    @Override
    public int getColumnCount() {
        return matrix == null ? 0 : DATA_COLUMN_OFFSET + visibleDataColumnCount();
    }

    @Override
    public String getColumnName(int column) {
        if (column == ROW_INDEX_COLUMN) {
            return ROW_HEADER_LABEL;
        }
        int oneBasedCol = columnOffset + (column - DATA_COLUMN_OFFSET) + 1;
        return String.format(Locale.ROOT, COLUMN_HEADER_FORMAT, oneBasedCol);
    }

    @Override
    public Object getValueAt(int rowIndex, int columnIndex) {
        if (matrix == null) {
            return "";
        }
        if (columnIndex == ROW_INDEX_COLUMN) {
            return rowIndex + 1;
        }
        int matrixCol = columnOffset + (columnIndex - DATA_COLUMN_OFFSET);
        return MatrixTextFormatter.formatElement(matrix, rowIndex, matrixCol);
    }

    @Override
    public boolean isCellEditable(int rowIndex, int columnIndex) {
        return false;
    }
}
