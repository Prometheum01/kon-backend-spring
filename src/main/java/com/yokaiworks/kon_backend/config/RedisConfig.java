package com.yokaiworks.kon_backend.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yokaiworks.kon_backend.watchparty.redis.RoomEventListener;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.listener.PatternTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;
import org.springframework.data.redis.listener.adapter.MessageListenerAdapter;

/**
 * Redis Pub/Sub konfigürasyonu.
 * Node.js servisi "watchparty:events" kanalına publish eder.
 * Spring bu kanalı dinler ve DB'ye yazar.
 */
@Configuration
public class RedisConfig {

    // Node.js'in publish ettiği kanal
    private static final String CHANNEL = "watchparty:events";

    @Bean
    public RedisMessageListenerContainer redisListenerContainer(
            RedisConnectionFactory connectionFactory,
            MessageListenerAdapter listenerAdapter
    ) {
        RedisMessageListenerContainer container = new RedisMessageListenerContainer();
        container.setConnectionFactory(connectionFactory);
        container.addMessageListener(listenerAdapter, new PatternTopic(CHANNEL));
        return container;
    }

    @Bean
    public MessageListenerAdapter listenerAdapter(RoomEventListener listener) {
        // "onMessage" metodu çağrılacak
        return new MessageListenerAdapter(listener, "onMessage");
    }

    @Bean
    public ObjectMapper objectMapper() {
        return new ObjectMapper();
    }
}