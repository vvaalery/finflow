package com.finance.backend.service;

import com.finance.backend.client.ForecastServiceClient;
import com.finance.backend.dto.response.ForecastResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
@RequiredArgsConstructor
public class ForecastService {
    public static final int MIN_HISTORY_MONTHS = 6;

    private record CachedRisk(ForecastServiceClient.Risk risk, long at) {}

    private final ForecastServiceClient client;
    private final Map<UUID, CachedRisk> riskCache = new ConcurrentHashMap<>();

    public ForecastResponse generate(UUID companyId, int months, String method, String scenario) {
        ForecastResponse response = client.generate(companyId, months, method, scenario);
        riskCache.remove(companyId);
        log.info("Forecast risk cache invalidated for company {}", companyId);
        return response;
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
            log.info("Forecast risk cache hit for company {}", companyId);
            return cached.risk();
        }

        ForecastServiceClient.Risk fresh = client.risk(companyId);
        riskCache.put(companyId, new CachedRisk(fresh, now));
        log.info("Forecast risk cache miss for company {}", companyId);
        return fresh;
    }
}
