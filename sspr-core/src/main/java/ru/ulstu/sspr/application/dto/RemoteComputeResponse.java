package ru.ulstu.sspr.application.dto;

/**
 * Application-level response DTO pairing the computed matrix result with
 * remote service execution metadata.
 */
public record RemoteComputeResponse(
        ComputeResponse result,
        int statusCode,
        String targetUrl,
        String resolvedTargetIp,
        String serverHost,
        String serverAddress,
        String requestId,
        long elapsedMs
) {
}
