package com.worksy;

import jakarta.persistence.EntityManagerFactory;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.test.context.TestPropertySource;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@TestPropertySource("classpath:test-security.properties")
class WorksyApplicationTests {

	@Autowired
	private DataSource dataSource;

	@Autowired
	private EntityManagerFactory entityManagerFactory;

	@Autowired
	private Environment environment;

	@Test
	void contextLoads() {
		assertThat(environment.getProperty("spring.application.name")).isEqualTo("worksy");
		assertThat(environment.getProperty("spring.datasource.url")).isNotBlank();
		assertThat(environment.getProperty("spring.datasource.username")).isNotBlank();
		assertThat(environment.getProperty("spring.jpa.hibernate.ddl-auto")).isNotBlank();
		assertThat(environment.getProperty("server.port")).isNotBlank();
	}

	@Test
	void connectsToLiveMySqlAndValidatesAllCoreEntities() throws Exception {
		try (Connection connection = dataSource.getConnection();
			 Statement statement = connection.createStatement();
			 ResultSet rs = statement.executeQuery("SELECT DATABASE()")) {
			assertThat(connection.isValid(5)).isTrue();
			assertThat(connection.getMetaData().getDatabaseProductName()).containsIgnoringCase("MySQL");
			assertThat(rs.next()).isTrue();
			assertThat(rs.getString(1)).isEqualTo("worksy");
		}

		assertThat(entityManagerFactory.getMetamodel().getEntities()).hasSize(15);
	}
}
