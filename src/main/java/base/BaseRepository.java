package base;

import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.Properties;

public abstract class BaseRepository<T, ID> {

    private record ConnectionConfig(String url, String user, String password) {
    }

    private static volatile ConnectionConfig connectionConfig;

    static void configureConnection(String url, String user, String password) {
        if (url == null || url.isBlank() || user == null || user.isBlank() || password == null) {
            throw new IllegalArgumentException("Invalid database configuration");
        }
        connectionConfig = new ConnectionConfig(url, user, password);
    }

    static void resetConnectionConfig() {
        connectionConfig = null;
    }

    private static ConnectionConfig getConnectionConfig() {
        ConnectionConfig config = connectionConfig;
        if (config != null) {
            return config;
        }

        synchronized (BaseRepository.class) {
            if (connectionConfig == null) {
                connectionConfig = loadFromProperties();
            }
            return connectionConfig;
        }
    }

    private static ConnectionConfig loadFromProperties() {
        Properties properties = new Properties();

        try (InputStream input = BaseRepository.class
                .getClassLoader()
                .getResourceAsStream("database.properties")) {

            if (input == null) {
                throw new IllegalStateException("database.properties not found");
            }

            properties.load(input);
            String url = properties.getProperty("DB_URL");
            String user = properties.getProperty("DB_USERNAME");
            String password = properties.getProperty("DB_PASSWORD");

            if (url == null || url.isBlank() ||
                    user == null || user.isBlank() ||
                    password == null || password.isBlank()) {
                throw new IllegalStateException("Missing database properties");
            }

            return new ConnectionConfig(url, user, password);

        } catch (IOException e) {
            throw new IllegalStateException("Failed to load database properties", e);
        }
    }

    protected static Connection getConnection() throws SQLException {
        ConnectionConfig config = getConnectionConfig();
        return DriverManager.getConnection(config.url(), config.user(), config.password());
    }

    // Hämtar en sak av typ T om man matar in ett ID i funktionen
    public abstract Optional<T> getById(ID id) throws SQLException;

    // Hämtar alla saker av typ T och returnerar en lista
    public abstract List<T> getAll() throws SQLException;

    public abstract void save(T entity) throws SQLException;

    public abstract void update(T entity) throws SQLException;

    public abstract void deleteById(ID id) throws SQLException;
}
