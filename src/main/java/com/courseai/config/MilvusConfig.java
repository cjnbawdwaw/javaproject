package com.courseai.config;

import io.milvus.client.MilvusServiceClient;
import io.milvus.param.ConnectParam;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;

import java.util.concurrent.TimeUnit;

@Configuration
public class MilvusConfig {

    @Value("${milvus.host}")
    private String host;

    @Value("${milvus.port}")
    private int port;

    @Value("${milvus.username}")
    private String username;

    @Value("${milvus.password}")
    private String password;

    @Value("${milvus.database}")
    private String database;

    @Bean
    @Lazy
    public MilvusServiceClient milvusServiceClient() {
        ConnectParam.Builder builder = ConnectParam.newBuilder()
                .withHost(host)
                .withPort(port)
                .withDatabaseName(database)
                .withConnectTimeout(30, TimeUnit.SECONDS)
                .withKeepAliveTime(60, TimeUnit.SECONDS)
                .withIdleTimeout(24, TimeUnit.HOURS);

        if (username != null && !username.isEmpty()) {
            builder.withAuthorization(username, password);
        }

        return new MilvusServiceClient(builder.build());
    }
}
