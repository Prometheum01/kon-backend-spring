package com.yokaiworks.kon_backend.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yokaiworks.kon_backend.watchparty.redis.RoomEventListener;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;

/**
 * Redis Pub/Sub konfigürasyonu.
 * Node.js servisi "watchparty:events" kanalına publish eder.
 * Spring bu kanalı dinler ve DB'ye yazar.
 */
@Configuration
public class RedisConfig {
    private static final String CHANNEL = "watchparty:events";

    @Bean
    public RedisMessageListenerContainer redisListenerContainer(
            RedisConnectionFactory connectionFactory,
            RoomEventListener roomEventListener
    ) {
        RedisMessageListenerContainer container = new RedisMessageListenerContainer();
        container.setConnectionFactory(connectionFactory);
        // RoomEventListener direkt MessageListener implement ettiği için
        // adapter'a gerek yok — direkt kayıt et
        container.addMessageListener(roomEventListener, new ChannelTopic(CHANNEL));
        return container;
    }
}