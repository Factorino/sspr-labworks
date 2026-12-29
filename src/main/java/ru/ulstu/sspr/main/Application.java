package ru.ulstu.sspr.main;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.UnsupportedLookAndFeelException;

import ru.ulstu.sspr.application.interactor.CompareMatrixFilesInteractor;
import ru.ulstu.sspr.application.interactor.CreateLargeMatrixInteractor;
import ru.ulstu.sspr.application.interactor.SaveMatrixToFileInteractor;
import ru.ulstu.sspr.application.interactor.SortMatrixRowsInteractor;
import ru.ulstu.sspr.application.port.ExecutionTimerPort;
import ru.ulstu.sspr.application.port.MatrixFactoryPort;
import ru.ulstu.sspr.application.port.MatrixFileComparePort;
import ru.ulstu.sspr.application.port.MatrixRowSortPort;
import ru.ulstu.sspr.application.port.MatrixTextFilePort;
import ru.ulstu.sspr.domain.service.MatrixGenerator;
import ru.ulstu.sspr.domain.service.MatrixRowSortService;
import ru.ulstu.sspr.infrastructure.benchmark.SystemExecutionTimer;
import ru.ulstu.sspr.infrastructure.parallel.SequentialMatrixRowSorter;
import ru.ulstu.sspr.infrastructure.storage.AdaptiveMatrixFactory;
import ru.ulstu.sspr.infrastructure.storage.StreamingMatrixFileComparator;
import ru.ulstu.sspr.infrastructure.storage.TextFileMatrixStorage;
import ru.ulstu.sspr.presentation.gui.MatrixGuiFrame;

/**
 * Composition root launching the Lab 2.2 multithreaded Swing GUI application.
 */
public final class Application {
    private Application() {
    }

    public static void main(String[] args) {
        configureLookAndFeel();

        MatrixGenerator generator = new MatrixGenerator();
        MatrixRowSortService sortService = new MatrixRowSortService();
        ExecutionTimerPort executionTimer = new SystemExecutionTimer();
        MatrixFactoryPort matrixFactory = new AdaptiveMatrixFactory(generator);
        MatrixRowSortPort sequentialSorter = new SequentialMatrixRowSorter(sortService);
        MatrixTextFilePort textFileStorage = new TextFileMatrixStorage();
        MatrixFileComparePort fileComparator = new StreamingMatrixFileComparator();

        CreateLargeMatrixInteractor createMatrixInteractor = new CreateLargeMatrixInteractor(
                matrixFactory,
                executionTimer
        );
        SortMatrixRowsInteractor sortMatrixInteractor = new SortMatrixRowsInteractor(
                sequentialSorter,
                executionTimer
        );
        SaveMatrixToFileInteractor saveMatrixInteractor = new SaveMatrixToFileInteractor(
                textFileStorage,
                executionTimer
        );
        CompareMatrixFilesInteractor compareFilesInteractor = new CompareMatrixFilesInteractor(
                fileComparator,
                executionTimer
        );

        SwingUtilities.invokeLater(() -> {
            MatrixGuiFrame frame = new MatrixGuiFrame(
                    createMatrixInteractor,
                    sortMatrixInteractor,
                    saveMatrixInteractor,
                    compareFilesInteractor
            );
            frame.setVisible(true);
        });
    }

    private static void configureLookAndFeel() {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (ClassNotFoundException
                | InstantiationException
                | IllegalAccessException
                | UnsupportedLookAndFeelException ignored) {
            // Fall back to default Swing Look and Feel.
        }
    }
}
