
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

@Configuration
public class RabbitConfig {
    @Bean
    public DirectExchange listingsExchange() {
        return new DirectExchange("listings.direct");
    }

    @Bean
    public Queue messagesQueue() {
        return QueueBuilder.durable("listings.messages")
                .quorum()
                .deliveryLimit(3)
                .deadLetterExchange("listings.messages.dlx")
                .deadLetterRoutingKey("listings.messages.dlq")
                .build();
    }

    @Bean
    public Queue deadLetterQueue() {
        return QueueBuilder.durable("listings.messages.dlq").build();
    }

    @Bean
    public DirectExchange deadLetterExchange() {
        return new DirectExchange("listings.messages.dlx");
    }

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
