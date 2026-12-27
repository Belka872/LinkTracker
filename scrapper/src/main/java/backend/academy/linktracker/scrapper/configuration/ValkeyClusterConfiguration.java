package backend.academy.linktracker.scrapper.configuration;

import io.lettuce.core.RedisURI;
import io.lettuce.core.resource.DnsResolver;
import io.lettuce.core.resource.SocketAddressResolver;
import java.net.SocketAddress;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.data.redis.autoconfigure.ClientResourcesBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ValkeyClusterConfiguration {

    @Bean
    @ConditionalOnProperty(
            prefix = "app.valkey.cluster",
            name = "local-docker-nat-enabled",
            havingValue = "true",
            matchIfMissing = true)
    ClientResourcesBuilderCustomizer valkeyClusterDockerNatCustomizer(
            @Value("${app.valkey.cluster.docker-host:host.docker.internal}") String dockerHost,
            @Value("${app.valkey.cluster.local-host:127.0.0.1}") String localHost) {
        SocketAddressResolver dockerNatResolver = new SocketAddressResolver(DnsResolver.unresolved()) {
            @Override
            public SocketAddress resolve(RedisURI redisURI) {
                if (!dockerHost.equalsIgnoreCase(redisURI.getHost())) {
                    return super.resolve(redisURI);
                }
                RedisURI localUri =
                        RedisURI.builder(redisURI).withHost(localHost).build();
                return super.resolve(localUri);
            }
        };
        return builder -> builder.socketAddressResolver(dockerNatResolver);
    }
}
