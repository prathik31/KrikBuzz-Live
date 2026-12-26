package com.krikbuzz.krikbuzz_backend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@SpringBootApplication(scanBasePackages = "com.krikbuzz")
@EntityScan("com.krikbuzz")
@EnableJpaRepositories("com.krikbuzz")
public class KrikbuzzBackendApplication {

	public static void main(String[] args) {
		SpringApplication.run(KrikbuzzBackendApplication.class, args);
	}

}
