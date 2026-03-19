package com.paymentgateway.aml;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.kafka.annotation.EnableKafka;

@SpringBootApplication
@EnableKafka
public class AmlServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(AmlServiceApplication.class, args);
    }
}
