import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.util.Properties;

public class Database {
    public static Connection connect() throws Exception {
        Properties settings = new Properties();

        try (InputStream file = Database.class.getClassLoader()
                .getResourceAsStream("db.properties")) {
            if (file == null) {
                throw new Exception("db.properties was not found.");
            }
            settings.load(file);
        }

        return DriverManager.getConnection(
                settings.getProperty("db.url"),
                settings.getProperty("db.user"),
                settings.getProperty("db.password")
        );
    }
}
