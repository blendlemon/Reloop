package es.reloop;

import org.springframework.boot.SpringApplication;

public class TestReloopApplication {

	public static void main(String[] args) {
		SpringApplication.from(ReloopApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
