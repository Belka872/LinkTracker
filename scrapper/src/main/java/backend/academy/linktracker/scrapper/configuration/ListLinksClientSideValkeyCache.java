package backend.academy.linktracker.scrapper.configuration;

import backend.academy.linktracker.scrapper.dto.ListLinksResponse;
import com.google.common.cache.Cache;
import io.lettuce.core.TrackingArgs;
import io.lettuce.core.api.StatefulRedisConnection;
import io.lettuce.core.api.push.PushMessage;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.Callable;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.support.AbstractValueAdaptingCache;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Slf4j
public class ListLinksClientSideValkeyCache extends AbstractValueAdaptingCache {
    private final String name;
    private final Duration ttl;
    private final ObjectMapper objectMapper;
    private final StatefulRedisConnection<String, String> connection;
    private final Cache<String, ListLinksResponse> localCache;

    public ListLinksClientSideValkeyCache(
            String name,
            Duration ttl,
            ObjectMapper objectMapper,
            StatefulRedisConnection<String, String> connection,
            Cache<String, ListLinksResponse> localCache) {
        super(false);
        this.name = name;
        this.ttl = ttl;
        this.objectMapper = objectMapper;
        this.connection = connection;
        this.localCache = localCache;
        connection.addListener(this::handleInvalidation);
        connection.sync().clientTracking(new TrackingArgs().enabled(true).bcast());
    }

    @Override
    public String getName() {
        return name;
    }

    @Override
    public Object getNativeCache() {
        return localCache;
    }

    @Override
    protected Object lookup(Object key) {
        String cacheKey = keyString(key);
        ListLinksResponse local = localCache.getIfPresent(cacheKey);
        if (local != null) {
            String json = connection.sync().get(cacheKey);
            if (json == null) {
                localCache.invalidate(cacheKey);
                return null;
            }
            ListLinksResponse remote = read(json);
            if (!remote.equals(local)) {
                localCache.put(cacheKey, remote);
                return remote;
            }
            return local;
        }
        String json = connection.sync().get(cacheKey);
        if (json == null) {
            return null;
        }
        ListLinksResponse response = read(json);
        localCache.put(cacheKey, response);
        return response;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> T get(Object key, Callable<T> valueLoader) {
        String cacheKey = keyString(key);
        Object value = lookup(key);
        if (value != null) {
            return (T) value;
        }
        try {
            T loaded = valueLoader.call();
            put(cacheKey, loaded);
            return loaded;
        } catch (Exception e) {
            throw new ValueRetrievalException(key, valueLoader, e);
        }
    }

    @Override
    public void put(Object key, Object value) {
        if (value == null) {
            return;
        }
        if (!(value instanceof ListLinksResponse response)) {
            throw new IllegalArgumentException("Client-side Valkey cache supports only ListLinksResponse values");
        }
        String cacheKey = keyString(key);
        connection.sync().psetex(cacheKey, ttl.toMillis(), write(response));
        localCache.put(cacheKey, response);
    }

    @Override
    public void evict(Object key) {
        String cacheKey = keyString(key);
        connection.sync().del(cacheKey);
        localCache.invalidate(cacheKey);
    }

    @Override
    public void clear() {
        List<String> keys = connection.sync().keys("*");
        if (!keys.isEmpty()) {
            connection.sync().del(keys.toArray(String[]::new));
        }
        localCache.invalidateAll();
    }

    private String write(ListLinksResponse response) {
        return write(objectMapper, response);
    }

    private ListLinksResponse read(String json) {
        return read(objectMapper, json);
    }

    private void handleInvalidation(PushMessage message) {
        if (!"invalidate".equalsIgnoreCase(message.getType())) {
            return;
        }
        List<Object> content = message.getContent(ListLinksClientSideValkeyCache::decode);
        if (content.isEmpty() || content.getFirst() == null) {
            log.debug("Received full Valkey client-side invalidation for cache {}", name);
            localCache.invalidateAll();
            return;
        }
        Object keys = content.getFirst();
        if (keys instanceof Collection<?> collection) {
            log.debug("Received Valkey client-side invalidation for cache {} keys {}", name, collection);
            collection.forEach(key -> localCache.invalidate(keyString(key)));
        } else {
            log.debug("Received Valkey client-side invalidation for cache {} key {}", name, keys);
            localCache.invalidate(keyString(keys));
        }
    }

    private static String decode(ByteBuffer buffer) {
        return StandardCharsets.UTF_8.decode(buffer).toString();
    }

    private static String write(ObjectMapper objectMapper, ListLinksResponse response) {
        try {
            return objectMapper.writeValueAsString(response);
        } catch (JacksonException e) {
            throw new IllegalStateException("Failed to serialize ListLinksResponse for Valkey cache", e);
        }
    }

    private static ListLinksResponse read(ObjectMapper objectMapper, String json) {
        try {
            return objectMapper.readValue(json, ListLinksResponse.class);
        } catch (JacksonException e) {
            throw new IllegalStateException("Failed to deserialize ListLinksResponse from Valkey cache", e);
        }
    }

    private static String keyString(Object key) {
        if (key instanceof ByteBuffer buffer) {
            return decode(buffer);
        }
        return String.valueOf(key);
    }
}
