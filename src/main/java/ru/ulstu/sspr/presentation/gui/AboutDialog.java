package ru.ulstu.sspr.presentation.gui;

import java.awt.Component;
import javax.swing.JOptionPane;

/**
 * Displays coursework, laboratory work, and variant metadata in a clean dialog.
 */
final class AboutDialog {
    private static final String DIALOG_TITLE = "О программе";
    private static final String CONTENT_HTML =
            "<html><body style='width: 380px; font-family: sans-serif;'>"
                    + "<h3 style='margin-top: 0;'>Генератор и сортировка больших матриц</h3>"
                    + "<table cellpadding='4' cellspacing='0'>"
                    + "<tr><td><b>Дисциплина:</b></td>"
                    + "<td>Современные сервисные платформенные решения (ССПР)</td></tr>"
                    + "<tr><td><b>Вуз:</b></td>"
                    + "<td>УлГТУ, кафедра «Информационные системы»</td></tr>"
                    + "<tr><td><b>Работа:</b></td>"
                    + "<td>Часть 2, ЛР № 2 — многопоточное GUI-приложение с сохранением и сравнением матриц</td></tr>"
                    + "<tr><td><b>Вариант 20:</b></td>"
                    + "<td>Упорядочить строки матрицы по возрастанию первых элементов</td></tr>"
                    + "<tr><td><b>Студент:</b></td>"
                    + "<td>Масенкин М.С.</td></tr>"
                    + "<tr><td><b>Платформа:</b></td>"
                    + "<td>Java 21 (LTS), Swing, страничное дисковое хранение</td></tr>"
                    + "</table>"
                    + "</body></html>";

    private AboutDialog() {
    }

    static void show(Component parent) {
        JOptionPane.showMessageDialog(parent, CONTENT_HTML, DIALOG_TITLE, JOptionPane.INFORMATION_MESSAGE);
    }
}
