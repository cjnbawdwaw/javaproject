package com.courseai.config;

import com.courseai.common.constant.Constants;
import org.springframework.amqp.core.*;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    @Bean
    public MessageConverter messageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    // ==================== Exchange ====================
    @Bean
    public TopicExchange learningExchange() {
        return new TopicExchange(Constants.MQ_EXCHANGE_LEARNING, true, false);
    }

    // ==================== Queues ====================
    @Bean
    public Queue progressQueue() {
        return QueueBuilder.durable(Constants.MQ_QUEUE_PROGRESS)
                .withArgument("x-dead-letter-exchange", Constants.MQ_EXCHANGE_LEARNING + ".dlx")
                .build();
    }

    @Bean
    public Queue recordQueue() {
        return QueueBuilder.durable(Constants.MQ_QUEUE_RECORD)
                .withArgument("x-dead-letter-exchange", Constants.MQ_EXCHANGE_LEARNING + ".dlx")
                .build();
    }

    @Bean
    public Queue logQueue() {
        return QueueBuilder.durable(Constants.MQ_QUEUE_LOG).build();
    }

    // ==================== Bindings ====================
    @Bean
    public Binding progressBinding() {
        return BindingBuilder.bind(progressQueue())
                .to(learningExchange())
                .with(Constants.MQ_ROUTING_KEY_PROGRESS);
    }

    @Bean
    public Binding recordBinding() {
        return BindingBuilder.bind(recordQueue())
                .to(learningExchange())
                .with(Constants.MQ_ROUTING_KEY_RECORD);
    }

    @Bean
    public Binding logBinding() {
        return BindingBuilder.bind(logQueue())
                .to(learningExchange())
                .with(Constants.MQ_ROUTING_KEY_LOG);
    }
}
