package ru.ulstu.sspr.integration;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import ru.ulstu.sspr.application.dto.DistributedBenchmarkResponse;
import ru.ulstu.sspr.main.SsprSpringApplication;
import ru.ulstu.sspr.presentation.http.CoordinatorController;
import ru.ulstu.sspr.presentation.http.WorkerController;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(
        classes = SsprSpringApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT
)
class SpringDistributedSoaIntegrationTest {
    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    void coordinatorDispatchesTwoAsyncWorkerCallsAndReturnsVerifiedSortedResult() {
        String baseUrl = "http://localhost:" + port;

        ResponseEntity<WorkerController.WorkerHealthResponse> workerHealth = restTemplate.getForEntity(
                baseUrl + "/api/v1/worker/health",
                WorkerController.WorkerHealthResponse.class
        );
        assertEquals(HttpStatus.OK, workerHealth.getStatusCode());
        assertNotNull(workerHealth.getBody());
        assertEquals("UP", workerHealth.getBody().status());

        CoordinatorController.BenchmarkApiRequest request = new CoordinatorController.BenchmarkApiRequest(
                1_004,
                1_004,
                false,
                2026L,
                true,
                List.of(baseUrl, baseUrl)
        );

        ResponseEntity<DistributedBenchmarkResponse> response = restTemplate.postForEntity(
                baseUrl + "/api/v1/coordinator/benchmark",
                request,
                DistributedBenchmarkResponse.class
        );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        DistributedBenchmarkResponse body = response.getBody();
        assertNotNull(body);
        assertEquals(1_004, body.matrix().rows());
        assertEquals(1_004, body.matrix().cols());
        assertTrue(body.sortedValid());
        assertTrue(body.matchesSequential());
        assertEquals(2, body.workers().size());
        assertEquals(502, body.workers().get(0).rowsSorted());
        assertEquals(502, body.workers().get(1).rowsSorted());
        assertTrue(body.timing().distributedNanos() > 0L);
    }
}
