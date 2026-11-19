package com.fleetflow.common;

import java.time.Instant;
import java.util.List;

public record ApiError(String code, String message, String correlationId, Instant timestamp, List<String> details) {}
