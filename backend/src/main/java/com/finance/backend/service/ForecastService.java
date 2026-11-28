package com.finance.backend.service;

import com.finance.backend.client.ForecastServiceClient;
import com.finance.backend.dto.response.ForecastResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
@RequiredArgsConstructor
public class ForecastService {
    public static final int MIN_HISTORY_MONTHS = 6;

    private record CachedRisk(ForecastServiceClient.Risk risk, long at) {}

    private final ForecastServiceClient client;
    private final Map<UUID, CachedRisk> riskCache = new ConcurrentHashMap<>();

    public ForecastResponse generate(UUID companyId, int months, String method, String scenario) {
        return client.generate(companyId, months, method, scenario);
    }

    public ForecastResponse latestOrNull(UUID companyId) {
        try {
            return client.latest(companyId);
        } catch (HttpClientErrorException.NotFound e) {
            return null;
        }
    }

    public ForecastServiceClient.Risk risk(UUID companyId) {
        long now = System.currentTimeMillis();
        CachedRisk cached = riskCache.get(companyId);

        if (cached != null && now - cached.at() < 300_000) {
            return cached.risk();
        }

        ForecastServiceClient.Risk fresh = client.risk(companyId);
        riskCache.put(companyId, new CachedRisk(fresh, now));
        return fresh;
    }
}
