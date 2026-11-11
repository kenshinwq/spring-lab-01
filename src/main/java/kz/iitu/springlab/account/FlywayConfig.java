package kz.iitu.springlab.account;

import org.flywaydb.core.Flyway;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import javax.sql.DataSource;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;

@Configuration
public class FlywayConfig {

    @Bean(initMethod = "migrate")
    public Flyway flyway(DataSource dataSource) {
        return Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                .baselineOnMigrate(true)
                .load();
    }

    /**
     * Ensures Flyway runs all versioned migrations (V1..V5) before Hibernate inspects or updates the schema.
     */
    @Bean
    public static BeanFactoryPostProcessor flywayBeforeJpaPostProcessor() {
        return beanFactory -> {
            if (beanFactory.containsBeanDefinition("entityManagerFactory")) {
                BeanDefinition emf = beanFactory.getBeanDefinition("entityManagerFactory");
                Set<String> dependsOn = new LinkedHashSet<>();
                if (emf.getDependsOn() != null) {
                    dependsOn.addAll(Arrays.asList(emf.getDependsOn()));
                }
                dependsOn.add("flyway");
                emf.setDependsOn(dependsOn.toArray(String[]::new));
            }
        };
    }
}
