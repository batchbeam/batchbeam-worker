package com.batchbeam.worker;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication(scanBasePackages = {"com.batchbeam.worker", "com.batchbeam.common"})
@ConfigurationPropertiesScan
@EnableScheduling
@EnableJpaRepositories(basePackages = {"com.batchbeam.worker", "com.batchbeam.common"})
@EntityScan(basePackages = {"com.batchbeam.worker", "com.batchbeam.common"})
public class BroadcastmailWorkerApplication {

	public static void main(String[] args) {
		SpringApplication.run(BroadcastmailWorkerApplication.class, args);
	}

}
