package com.vitormrock.finagent.ai;

import com.vitormrock.finagent.domain.BudgetMutationListener;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.time.YearMonth;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Cache em memória isolado por usuário/família para consultas repetidas ao Consultor IA.
 * Implementa BudgetMutationListener para invalidar automaticamente o cache do usuário
 * sempre que qualquer receita ou despesa daquela família sofrer alteração.
 */
@Component
public class AdvisorResponseCache implements BudgetMutationListener {

    public record CachedAdvisorEntry(
            String reply,
            List<String> executedTools,
            Instant cachedAt
    ) {
    }

    private record CacheKey(YearMonth yearMonth, String normalizedPrompt) {
    }

    private static final int MAX_ENTRIES_PER_USER = 64;
    private static final Duration ENTRY_TTL = Duration.ofMinutes(30);

    private final Map<String, Map<CacheKey, CachedAdvisorEntry>> cacheByUser = new ConcurrentHashMap<>();

    public Optional<CachedAdvisorEntry> find(String userId, YearMonth yearMonth, String rawMessage) {
        if (userId == null || yearMonth == null || rawMessage == null || rawMessage.isBlank()) {
            return Optional.empty();
        }
        Map<CacheKey, CachedAdvisorEntry> userCache = cacheByUser.get(userId);
        if (userCache == null) {
            return Optional.empty();
        }

        CacheKey key = new CacheKey(yearMonth, normalizePrompt(rawMessage));
        CachedAdvisorEntry entry = userCache.get(key);
        if (entry == null) {
            return Optional.empty();
        }

        if (Instant.now().isAfter(entry.cachedAt().plus(ENTRY_TTL))) {
            userCache.remove(key);
            return Optional.empty();
        }
        return Optional.of(entry);
    }

    public void put(
            String userId,
            YearMonth yearMonth,
            String rawMessage,
            String reply,
            List<String> executedTools
    ) {
        Objects.requireNonNull(userId, "UserId must not be null");
        Objects.requireNonNull(yearMonth, "YearMonth must not be null");
        if (rawMessage == null || rawMessage.isBlank() || reply == null || reply.isBlank()) {
            return;
        }

        Map<CacheKey, CachedAdvisorEntry> userCache = cacheByUser.computeIfAbsent(
                userId,
                ignored -> Collections.synchronizedMap(new LinkedHashMap<>(16, 0.75f, true) {
                    @Override
                    protected boolean removeEldestEntry(Map.Entry<CacheKey, CachedAdvisorEntry> eldest) {
                        return size() > MAX_ENTRIES_PER_USER;
                    }
                })
        );

        CacheKey key = new CacheKey(yearMonth, normalizePrompt(rawMessage));
        userCache.put(key, new CachedAdvisorEntry(
                reply,
                executedTools != null ? List.copyOf(executedTools) : List.of(),
                Instant.now()
        ));
    }

    @Override
    public void onUserBudgetMutated(String userId) {
        invalidateUser(userId);
    }

    public void invalidateUser(String userId) {
        if (userId != null) {
            cacheByUser.remove(userId);
        }
    }

    static String normalizePrompt(String message) {
        return message.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }
}
