package com.pizzalicious;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class PizzaLiciousApplication {
    public static void main(String[] args) {
        SpringApplication.run(PizzaLiciousApplication.class, args);
    }
}
