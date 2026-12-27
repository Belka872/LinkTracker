package backend.academy.linktracker.scrapper.configuration;

import backend.academy.linktracker.scrapper.dto.ListLinksResponse;
import backend.academy.linktracker.scrapper.properties.ValkeyCacheProperties;
import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import io.lettuce.core.RedisClient;
import io.lettuce.core.api.StatefulRedisConnection;
import io.lettuce.core.codec.StringCodec;
import io.lettuce.core.protocol.ProtocolVersion;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cache.CacheManager;
import org.springframework.cache.support.NoOpCacheManager;
import org.springframework.cache.support.SimpleCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.serializer.JacksonJsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import org.springframework.data.redis.serializer.StringRedisSerializer;
import tools.jackson.databind.ObjectMapper;

@Configuration
public class ValkeyCacheConfiguration {
    public static final String LINK_LIST_CACHE = "link-list";

    @Bean
    @ConditionalOnProperty(prefix = "app.valkey.cache", name = "enabled", havingValue = "false")
    CacheManager noOpCacheManager() {
        return new NoOpCacheManager();
    }

    @Bean(destroyMethod = "close")
    @ConditionalOnProperty(prefix = "app.valkey.cache", name = "enabled", havingValue = "true", matchIfMissing = true)
    @ConditionalOnProperty(prefix = "app.valkey.cache", name = "client-side-enabled", havingValue = "true")
    StatefulRedisConnection<String, String> clientSideValkeyConnection(RedisConnectionFactory connectionFactory) {
        if (!(connectionFactory instanceof LettuceConnectionFactory lettuceConnectionFactory)
                || !(lettuceConnectionFactory.getRequiredNativeClient() instanceof RedisClient redisClient)) {
            throw new IllegalStateException("Client-side Valkey cache requires a standalone Lettuce Redis client");
        }
        redisClient.setOptions(redisClient
                .getOptions()
                .mutate()
                .protocolVersion(ProtocolVersion.RESP3)
                .build());
        return redisClient.connect(StringCodec.UTF8);
    }

    @Bean
    @ConditionalOnProperty(prefix = "app.valkey.cache", name = "enabled", havingValue = "true", matchIfMissing = true)
    @ConditionalOnProperty(prefix = "app.valkey.cache", name = "client-side-enabled", havingValue = "true")
    CacheManager clientSideCacheManager(
            ValkeyCacheProperties properties,
            ObjectMapper objectMapper,
            StatefulRedisConnection<String, String> connection) {
        Cache<String, ListLinksResponse> localCache = CacheBuilder.newBuilder()
                .maximumSize(properties.getClientSideMaxSize())
                .expireAfterWrite(properties.getListLinksTtl().toMillis(), TimeUnit.MILLISECONDS)
                .build();
        ListLinksClientSideValkeyCache cache = new ListLinksClientSideValkeyCache(
                LINK_LIST_CACHE, properties.getListLinksTtl(), objectMapper, connection, localCache);
        SimpleCacheManager cacheManager = new SimpleCacheManager();
        cacheManager.setCaches(List.of(cache));
        return cacheManager;
    }

    @Bean
    @ConditionalOnProperty(prefix = "app.valkey.cache", name = "enabled", havingValue = "true", matchIfMissing = true)
    @ConditionalOnProperty(
            prefix = "app.valkey.cache",
            name = "client-side-enabled",
            havingValue = "false",
            matchIfMissing = true)
    CacheManager cacheManager(
            RedisConnectionFactory connectionFactory, ValkeyCacheProperties properties, ObjectMapper objectMapper) {
        JacksonJsonRedisSerializer<ListLinksResponse> valueSerializer =
                new JacksonJsonRedisSerializer<>(objectMapper, ListLinksResponse.class);

        RedisCacheConfiguration cacheConfiguration = RedisCacheConfiguration.defaultCacheConfig()
                .entryTtl(properties.getListLinksTtl())
                .disableCachingNullValues()
                .serializeKeysWith(
                        RedisSerializationContext.SerializationPair.fromSerializer(new StringRedisSerializer()))
                .serializeValuesWith(RedisSerializationContext.SerializationPair.fromSerializer(valueSerializer));

        return RedisCacheManager.builder(connectionFactory)
                .cacheDefaults(cacheConfiguration)
                .transactionAware()
                .build();
    }
}
