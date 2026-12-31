package cat.itacademy.battleship_api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class BattleshipApiApplication {

	public static void main(String[] args) {
		SpringApplication.run(BattleshipApiApplication.class, args);
	}

}
