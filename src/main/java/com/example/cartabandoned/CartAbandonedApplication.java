package com.example.cartabandoned;

import com.example.cartabandoned.detector.AbandonedCartProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(AbandonedCartProperties.class)
public class CartAbandonedApplication {
    public static void main(String[] args) {
        SpringApplication.run(CartAbandonedApplication.class, args);
    }
}
