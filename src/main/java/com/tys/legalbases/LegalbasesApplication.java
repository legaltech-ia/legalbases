package com.tys.legalbases;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

// El barrido nocturno del OKF (OkfSyncService) es lo primero que programa este servicio.
@EnableScheduling
@SpringBootApplication
public class LegalbasesApplication {

	public static void main(String[] args) {
		SpringApplication.run(LegalbasesApplication.class, args);
	}

}