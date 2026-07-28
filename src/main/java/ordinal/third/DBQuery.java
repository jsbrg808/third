package ordinal.third;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;

public class DBQuery {
    public static void main(String[] args) {
        String url = "jdbc:mariadb://localhost:3306/test";
        String user = "scott";
        String password = "tiger";
        
        try (Connection conn = DriverManager.getConnection(url, user, password);
             Statement stmt = conn.createStatement()) {
            
            System.out.println("--- Current Columns of pokemon_species_csv ---");
            try (ResultSet rs = stmt.executeQuery("DESCRIBE pokemon_species_csv")) {
                while (rs.next()) {
                    System.out.println(rs.getString(1));
                }
            }
            
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
