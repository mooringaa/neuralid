package neuralid.backend;

import neuralid.backend.auth.ResearcherCommands;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.ConfigurableApplicationContext;

@SpringBootApplication
public class BackendApplication {

	public static void main(String[] args) {
		SpringApplication app = new SpringApplication(BackendApplication.class);
		// Araştırmacı komutu (ör. --issue-codes=20): web sunucusu açılmaz, komut bitince çıkılır.
		// Böylece çalışan bir backend'in yanında da port çakışmadan kullanılabilir.
		boolean command = ResearcherCommands.isCommand(args);
		if (command) {
			app.setWebApplicationType(WebApplicationType.NONE);
		}
		ConfigurableApplicationContext context = app.run(args);
		if (command) {
			System.exit(SpringApplication.exit(context));
		}
	}

}
