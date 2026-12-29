package ru.ulstu.sspr.unit.presentation;

import org.junit.jupiter.api.Test;

import ru.ulstu.sspr.domain.model.DoubleMatrix;
import ru.ulstu.sspr.domain.model.IntMatrix;
import ru.ulstu.sspr.presentation.gui.MatrixTableModel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MatrixTableModelTest {
    @Test
    void slidesColumnWindowAndFormatsCellsAcrossLargeColumnCounts() {
        int[][] data = new int[3][10];
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 10; c++) {
                data[r][c] = r * 100 + c;
            }
        }

        MatrixTableModel model = new MatrixTableModel(4);
        model.setMatrix(new IntMatrix(data));

        assertEquals(3, model.getRowCount());
        assertEquals(5, model.getColumnCount());
        assertEquals("Строка", model.getColumnName(0));
        assertEquals("C1", model.getColumnName(1));
        assertEquals("C4", model.getColumnName(4));
        assertEquals(1, model.getValueAt(0, 0));
        assertEquals("0", model.getValueAt(0, 1));
        assertEquals("203", model.getValueAt(2, 4));
        assertFalse(model.isCellEditable(0, 1));

        model.setColumnOffset(8);
        assertEquals(6, model.columnOffset());
        assertEquals("C7", model.getColumnName(1));
        assertEquals("C10", model.getColumnName(4));
        assertEquals("109", model.getValueAt(1, 4));
        assertEquals(4, model.toTableColumnIndex(9));
    }

    @Test
    void formatsFractionalValuesAndHandlesEmptyState() {
        MatrixTableModel model = new MatrixTableModel();
        assertEquals(0, model.getRowCount());
        assertEquals(0, model.getColumnCount());

        model.setMatrix(new DoubleMatrix(new double[][]{{1.5, -2.0}}));
        assertEquals("1.50", model.getValueAt(0, 1));
        assertEquals("-2.00", model.getValueAt(0, 2));

        assertThrows(IllegalArgumentException.class, () -> new MatrixTableModel(0));
    }
}
