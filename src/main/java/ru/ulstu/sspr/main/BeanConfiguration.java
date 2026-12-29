package ru.ulstu.sspr.main;

import java.util.concurrent.Executor;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.web.client.RestClient;

import ru.ulstu.sspr.application.interactor.DistributedBenchmarkInteractor;
import ru.ulstu.sspr.application.interactor.SortChunkInteractor;
import ru.ulstu.sspr.application.port.ChunkCodecPort;
import ru.ulstu.sspr.application.port.ExecutionTimerPort;
import ru.ulstu.sspr.application.port.RemoteChunkSortPort;
import ru.ulstu.sspr.domain.service.MatrixGenerator;
import ru.ulstu.sspr.domain.service.MatrixRowSortService;
import ru.ulstu.sspr.infrastructure.benchmark.SystemExecutionTimer;
import ru.ulstu.sspr.infrastructure.codec.BinaryMatrixChunkCodec;

/**
 * Spring IoC Composition Root wiring pure domain services, application interactors,
 * codecs, benchmark timers, and the async executor pool.
 */
@Configuration
public class BeanConfiguration {
    private static final String ASYNC_THREAD_PREFIX = "soa-rpc-worker-";
    private static final int ASYNC_QUEUE_CAPACITY = 64;

    @Bean
    public MatrixGenerator matrixGenerator() {
        return new MatrixGenerator();
    }

    @Bean
    public MatrixRowSortService matrixRowSortService() {
        return new MatrixRowSortService();
    }

    @Bean
    public ExecutionTimerPort executionTimerPort() {
        return new SystemExecutionTimer();
    }

    @Bean
    public ChunkCodecPort chunkCodecPort() {
        return new BinaryMatrixChunkCodec();
    }

    @Bean
    public SortChunkInteractor sortChunkInteractor(
            MatrixRowSortService sortService,
            ExecutionTimerPort executionTimer
    ) {
        return new SortChunkInteractor(sortService, executionTimer);
    }

    @Bean
    public DistributedBenchmarkInteractor distributedBenchmarkInteractor(
            MatrixGenerator matrixGenerator,
            MatrixRowSortService sortService,
            ExecutionTimerPort executionTimer,
            RemoteChunkSortPort remoteChunkSortPort
    ) {
        return new DistributedBenchmarkInteractor(
                matrixGenerator,
                sortService,
                executionTimer,
                remoteChunkSortPort
        );
    }

    @Bean
    public RestClient.Builder restClientBuilder() {
        return RestClient.builder();
    }

    @Bean(name = "workerTaskExecutor")
    public Executor workerTaskExecutor(@Value("${sspr.async-threads:4}") int asyncThreads) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(asyncThreads);
        executor.setMaxPoolSize(asyncThreads);
        executor.setQueueCapacity(ASYNC_QUEUE_CAPACITY);
        executor.setThreadNamePrefix(ASYNC_THREAD_PREFIX);
        executor.initialize();
        return executor;
    }
}
