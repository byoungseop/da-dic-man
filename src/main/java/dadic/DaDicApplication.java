package dadic;

import java.util.TimeZone;

import org.springframework.boot.Banner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class DaDicApplication {

    public static void main(String[] args) {
        System.setProperty("java.awt.headless", "true");
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Seoul"));
        if (args.length > 0 && "admin".equals(args[0])) {
            SpringApplication app = new SpringApplication(DaDicApplication.class);
            app.setWebApplicationType(WebApplicationType.NONE);
            app.setBannerMode(Banner.Mode.OFF);
            app.setAdditionalProfiles("admin-command");
            System.exit(SpringApplication.exit(app.run(args)));
        }
        SpringApplication.run(DaDicApplication.class, args);
    }
}
