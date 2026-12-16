package com.app.listings.messaging.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitAdmin;

/**
 * Configures RabbitMQ exchanges, queues and bindings.
 */

@Configuration
public class RabbitConfig {

    /**
     * Creates the main exchange.
     */
    @Bean
    public DirectExchange listingsExchange() {
        return new DirectExchange("listings.direct");
    }

    /**
     * Creates the main message queue.
     */
    @Bean
    public Queue messagesQueue() {
        return QueueBuilder.durable("listings.messages")
                .quorum()
                .deliveryLimit(3)
                .deadLetterExchange("listings.messages.dlx")
                .deadLetterRoutingKey("listings.messages.dlq")
                .build();
    }

    /**
     * Creates the dead-letter queue and the dead-letter exchange.
     */
    @Bean
    public Queue deadLetterQueue() {
        return QueueBuilder.durable("listings.messages.dlq").build();
    }

    @Bean
    public DirectExchange deadLetterExchange() {
        return new DirectExchange("listings.messages.dlx");
    }

    /**
     * Binds the main queue and the dead-letter queue to the main exchange.
     */
    @Bean
    public Binding messagesBinding() {
        return BindingBuilder.bind(messagesQueue())
                .to(listingsExchange())
                .with("listings.messages");
    }

    @Bean
    public Binding deadLetterBinding() {
        return BindingBuilder.bind(deadLetterQueue())
                .to(deadLetterExchange())
                .with("listings.messages.dlq");
    }

    /**
     * Creates the RabbitMQ message sender.
     */
    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);
        template.setExchange("listings.direct");
        return template;
    }

    @Bean
    public RabbitAdmin rabbitAdmin(ConnectionFactory connectionFactory) {
        return new RabbitAdmin(connectionFactory);
    }
}
